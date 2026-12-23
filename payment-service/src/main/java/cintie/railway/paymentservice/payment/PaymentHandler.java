package cintie.railway.paymentservice.payment;

import java.lang.management.ManagementFactory;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import cintie.railway.paymentservice.common.Idempotency;
import cintie.railway.paymentservice.events.Events;
import cintie.railway.paymentservice.events.PaymentMessages;
import cintie.railway.paymentservice.gateway.PaymentGateway;
import cintie.railway.paymentservice.outbox.OutboxService;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentHandler {

    private static final String CONSUMER = "payment-events";
    private static final String DEFAULT_CURRENCY = "BYN";
    /** Кто обработал: pid@имя-хоста. По этому значению видно распределение работы между экземплярами. */
    private static final String NODE = ManagementFactory.getRuntimeMXBean().getName();

    private final NamedParameterJdbcTemplate jdbc;
    private final Idempotency idem;
    private final OutboxService outbox;
    private final PaymentGateway gateway;
    private final MeterRegistry meters;

    /**
     * Списание денег за заказ. Всё в одной транзакции: заявка на платёж, обращение к шлюзу, итоговый статус
     * и событие в outbox. Ошибка в любой точке откатывает всё, сообщение будет обработано повторно.
     */
    @Transactional
    public void onOrderReserved(String messageId, PaymentMessages.Reserved p) {
        if (p == null || p.orderId() == null) {
            throw new IllegalArgumentException("В событии order.reserved нет orderId");
        }
        if (!idem.firstTime(messageId, CONSUMER)) {
            return;
        }

        boolean invalidAmount = p.amount() == null || p.amount().signum() <= 0;
        BigDecimal amount = invalidAmount ? BigDecimal.ZERO : p.amount().setScale(2, RoundingMode.HALF_UP);
        String currency = p.currency() == null || p.currency().isBlank() ? DEFAULT_CURRENCY : p.currency();
        UUID paymentId = UUID.randomUUID();

        // Занимаем платёж. Если по заказу он уже есть (другое сообщение с тем же orderId),
        // вставка ничего не делает, и мы выходим, не обращаясь к шлюзу: двойного списания не будет.
        // Параллельная вставка того же orderId ждёт коммита первой и тоже пропускается.
        int claimed = jdbc.update("""
                INSERT INTO payment (id, order_id, amount, currency, status, processed_by)
                VALUES (:id, :order, :amount, :currency, 'PENDING', :node)
                ON CONFLICT (order_id) DO NOTHING
                """, new MapSqlParameterSource()
                .addValue("id", paymentId).addValue("order", p.orderId())
                .addValue("amount", amount).addValue("currency", currency).addValue("node", NODE));
        if (claimed == 0) {
            log.info("Платёж по заказу {} уже существует, повторное списание пропущено", p.orderId());
            return;
        }

        PaymentGateway.Result result = invalidAmount
                ? new PaymentGateway.Result(false, "INVALID_AMOUNT")
                : gateway.charge(amount, currency);

        jdbc.update("""
                UPDATE payment SET status = :status, failure_reason = :reason, updated_at = now() WHERE id = :id
                """, new MapSqlParameterSource()
                .addValue("status", result.approved() ? PaymentStatus.COMPLETED.name() : PaymentStatus.FAILED.name())
                .addValue("reason", result.failureReason())
                .addValue("id", paymentId));

        if (result.approved()) {
            outbox.add(Events.PAYMENT_COMPLETED, Map.of("orderId", p.orderId(), "paymentId", paymentId,
                    "amount", amount, "currency", currency));
            meters.counter("railway.payments", "result", "completed").increment();
            log.info("Заказ {}: оплачено {} {}", p.orderId(), amount, currency);
        } else {
            outbox.add(Events.PAYMENT_FAILED, Map.of("orderId", p.orderId(), "paymentId", paymentId,
                    "reason", result.failureReason()));
            meters.counter("railway.payments", "result", "failed").increment();
            log.info("Заказ {}: платёж отклонён ({})", p.orderId(), result.failureReason());
        }
    }

    /** Возврат денег. Один возврат на заказ: повторные запросы безвредны. */
    @Transactional
    public void onRefundRequested(String messageId, PaymentMessages.RefundRequested p) {
        if (p == null || p.orderId() == null) {
            throw new IllegalArgumentException("В событии order.refund-requested нет orderId");
        }
        if (!idem.firstTime(messageId, CONSUMER)) {
            return;
        }

        // блокируем строку платежа: два возврата одного заказа не пройдут одновременно
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, amount, currency, status FROM payment WHERE order_id = :order FOR UPDATE
                """, Map.of("order", p.orderId()));
        if (rows.isEmpty()) {
            // ошибка данных, а не штатная ситуация: уйдёт в DLQ, где её увидит человек
            throw new IllegalStateException("По заказу " + p.orderId() + " нет платежа: возвращать нечего");
        }
        Map<String, Object> row = rows.get(0);
        UUID paymentId = (UUID) row.get("id");
        BigDecimal paid = (BigDecimal) row.get("amount");
        String currency = (String) row.get("currency");
        String status = (String) row.get("status");

        if (!PaymentStatus.COMPLETED.name().equals(status)
                && !PaymentStatus.PARTIALLY_REFUNDED.name().equals(status)
                && !PaymentStatus.REFUNDED.name().equals(status)) {
            log.warn("Заказ {}: платёж в статусе {}, возвращать нечего", p.orderId(), status);
            return;
        }

        BigDecimal amount = p.amount() == null ? paid : p.amount().setScale(2, RoundingMode.HALF_UP);
        if (amount.signum() <= 0 || amount.compareTo(paid) > 0) {
            throw new IllegalArgumentException("Сумма возврата " + amount + " не соответствует платежу " + paid);
        }

        UUID refundId = UUID.randomUUID();
        String reason = p.reason() == null ? null : p.reason().substring(0, Math.min(100, p.reason().length()));
        int inserted = jdbc.update("""
                INSERT INTO refund (id, payment_id, order_id, amount, currency, reason)
                VALUES (:id, :payment, :order, :amount, :currency, :reason)
                ON CONFLICT (order_id) DO NOTHING
                """, new MapSqlParameterSource()
                .addValue("id", refundId).addValue("payment", paymentId).addValue("order", p.orderId())
                .addValue("amount", amount).addValue("currency", currency).addValue("reason", reason));
        if (inserted == 0) {
            log.info("Заказ {}: возврат уже оформлен, повторный запрос пропущен", p.orderId());
            return;
        }

        gateway.refund(amount, currency);

        PaymentStatus newStatus = amount.compareTo(paid) == 0 ? PaymentStatus.REFUNDED : PaymentStatus.PARTIALLY_REFUNDED;
        jdbc.update("UPDATE payment SET status = :status, updated_at = now() WHERE id = :id",
                Map.of("status", newStatus.name(), "id", paymentId));

        outbox.add(Events.PAYMENT_REFUNDED, Map.of("orderId", p.orderId(), "paymentId", paymentId,
                "refundId", refundId, "amount", amount, "currency", currency));
        meters.counter("railway.refunds").increment();
        log.info("Заказ {}: возвращено {} {} ({})", p.orderId(), amount, currency, newStatus);
    }
}

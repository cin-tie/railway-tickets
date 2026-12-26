package cintie.railway.orderservice.saga;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import cintie.railway.orderservice.common.Idempotency;
import cintie.railway.orderservice.order.OrderEvents;
import cintie.railway.orderservice.order.OrderRepository;
import cintie.railway.orderservice.order.OrderStatus;
import cintie.railway.orderservice.order.OrderTransitions;
import cintie.railway.orderservice.order.PurchaseOrder;
import cintie.railway.orderservice.order.Ticket;
import cintie.railway.orderservice.order.TicketRepository;
import cintie.railway.orderservice.order.TicketStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Реакции заказа на события других сервисов. Каждый обработчик:
 *  1) отсекает дубль по messageId; 2) блокирует строку заказа; 3) смотрит на ТЕКУЩИЙ статус
 *  и действует только если событие ещё актуально. Опоздавшие и дублирующиеся события безвредны.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderSagaService {

    private static final String CONSUMER = "saga-events";
    private static final String INVENTORY = "inventory-service";
    private static final String PAYMENT = "payment-service";
    private static final String SCHEDULER = "scheduler";

    private final OrderRepository orders;
    private final TicketRepository tickets;
    private final OrderTransitions transitions;
    private final OrderEvents events;
    private final Idempotency idem;
    private final NamedParameterJdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final SecureRandom random = new SecureRandom();

    @Transactional
    public void onSeatsReserved(String messageId, SagaMessages.Reserved p) {
        UUID orderId = requireOrderId(p == null ? null : p.orderId());
        if (!idem.firstTime(messageId, CONSUMER)) {
            return;
        }
        PurchaseOrder o = lock(orderId);
        if (o == null) {
            return;
        }
        switch (o.getStatus()) {
            case PENDING -> {
                o.setExpiresAt(Instant.parse(p.expiresAt()));   // дедлайн оплаты задаёт inventory
                transitions.move(o, OrderStatus.RESERVED, "места удержаны", INVENTORY);
                events.reserved(o);
            }
            case CANCELLED -> {
                // заказ отменён (например, по таймауту), а места всё же забронировались: просим освободить
                log.warn("Места для уже отменённого заказа {}: повторно публикуем отмену", orderId);
                events.cancelled(o);
            }
            default -> log.info("seats.reserved для заказа {} в статусе {} проигнорирован", orderId, o.getStatus());
        }
    }

    @Transactional
    public void onSeatsRejected(String messageId, SagaMessages.Rejected p) {
        UUID orderId = requireOrderId(p == null ? null : p.orderId());
        if (!idem.firstTime(messageId, CONSUMER)) {
            return;
        }
        PurchaseOrder o = lock(orderId);
        if (o == null) {
            return;
        }
        if (o.getStatus() == OrderStatus.PENDING) {
            String reason = p.reason() == null || p.reason().isBlank() ? "SEATS_TAKEN" : p.reason();
            transitions.move(o, OrderStatus.REJECTED, "inventory отказал: " + reason, INVENTORY);
            o.setCancelReason(reason);
            o.setExpiresAt(null);
            tickets.updateStatus(o.getId(), TicketStatus.CANCELLED);
            // мест никто не держит (inventory откатил транзакцию целиком), событий больше не нужно
        } else {
            log.info("seats.rejected для заказа {} в статусе {} проигнорирован", orderId, o.getStatus());
        }
    }

    @Transactional
    public void onSeatsExpired(String messageId, SagaMessages.Expired p) {
        UUID orderId = requireOrderId(p == null ? null : p.orderId());
        if (!idem.firstTime(messageId, CONSUMER)) {
            return;
        }
        PurchaseOrder o = lock(orderId);
        if (o == null) {
            return;
        }
        if (o.getStatus() == OrderStatus.RESERVED) {
            transitions.cancel(o, "EXPIRED", INVENTORY);
        } else {
            log.info("seats.expired для заказа {} в статусе {} проигнорирован", orderId, o.getStatus());
        }
    }

    @Transactional
    public void onPaymentFailed(String messageId, SagaMessages.Failed p) {
        UUID orderId = requireOrderId(p == null ? null : p.orderId());
        if (!idem.firstTime(messageId, CONSUMER)) {
            return;
        }
        PurchaseOrder o = lock(orderId);
        if (o == null) {
            return;
        }
        if (o.getStatus() == OrderStatus.RESERVED) {
            transitions.cancel(o, "PAYMENT_FAILED", PAYMENT);
        } else {
            log.info("payment.failed для заказа {} в статусе {} проигнорирован", orderId, o.getStatus());
        }
    }

    @Transactional
    public void onPaymentCompleted(String messageId, SagaMessages.Completed p) {
        UUID orderId = requireOrderId(p == null ? null : p.orderId());
        if (!idem.firstTime(messageId, CONSUMER)) {
            return;
        }
        PurchaseOrder o = lock(orderId);
        if (o == null) {
            return;
        }
        switch (o.getStatus()) {
            case RESERVED -> {
                if (o.getExpiresAt() != null && Instant.now().isAfter(o.getExpiresAt())) {
                    // деньги списаны, но время удержания мест вышло: билеты не выпускаем, деньги возвращаем
                    transitions.cancel(o, "EXPIRED", PAYMENT);
                    events.refundRequested(o, "PAYMENT_AFTER_EXPIRY");
                } else {
                    confirm(o);
                }
            }
            case CANCELLED, REJECTED -> {
                // компенсация гонки: платёж пришёл для уже закрытого заказа
                log.warn("Оплата закрытого заказа {} ({}): запрашиваем возврат", orderId, o.getStatus());
                events.refundRequested(o, "PAYMENT_FOR_CLOSED_ORDER");
            }
            default -> log.info("payment.completed для заказа {} в статусе {} проигнорирован", orderId, o.getStatus());
        }
    }

    /** Заказы, на которые inventory не ответил за pending-timeout-minutes, отменяются. */
    @Scheduled(fixedDelayString = "${railway.timeout-check-ms:30000}")
    public void cancelStalePending() {
        List<UUID> ids = orders.findExpiredIds(OrderStatus.PENDING, Instant.now(), PageRequest.of(0, 50));
        for (UUID id : ids) {
            try {
                tx.executeWithoutResult(status -> timeout(id));
            } catch (RuntimeException e) {
                log.warn("Не удалось отменить зависший заказ {}: {}", id, e.getMessage());
            }
        }
    }

    private void timeout(UUID id) {
        orders.findForUpdate(id).ifPresent(o -> {
            // за время ожидания блокировки заказ мог продвинуться: решаем по актуальному статусу
            if (o.getStatus() == OrderStatus.PENDING && o.getExpiresAt() != null
                    && o.getExpiresAt().isBefore(Instant.now())) {
                transitions.cancel(o, "TIMEOUT", SCHEDULER);
                log.info("Заказ {} отменён: нет ответа от inventory", id);
            }
        });
    }

    /**
     * Деньги возвращены. Заказ в REFUND_PENDING становится REFUNDED. Для заказов, закрытых раньше
     * (возврат за оплату отменённого заказа), статус не меняется: возврат там был компенсацией.
     */
    @Transactional
    public void onPaymentRefunded(String messageId, SagaMessages.Refunded p) {
        UUID orderId = requireOrderId(p == null ? null : p.orderId());
        if (!idem.firstTime(messageId, CONSUMER)) {
            return;
        }
        PurchaseOrder o = lock(orderId);
        if (o == null) {
            return;
        }
        if (o.getStatus() == OrderStatus.REFUND_PENDING) {
            java.math.BigDecimal amount = p.amount() != null ? p.amount() : o.getRefundAmount();
            transitions.completeRefund(o, amount, PAYMENT);
        } else {
            log.info("payment.refunded для заказа {} в статусе {} проигнорирован", orderId, o.getStatus());
        }
    }

    /**
     * Рейс отменён в каталоге. Неоплаченные заказы отменяются, оплаченные получают возврат 100%.
     * Заказы блокируются по одному в порядке id, поэтому конкурирующие обработчики не зайдут в тупик.
     */
    @Transactional
    public void onTripCancelled(String messageId, SagaMessages.TripCancelled p) {
        if (p == null || p.tripId() == null) {
            throw new IllegalArgumentException("В событии trip.cancelled нет tripId");
        }
        if (!idem.firstTime(messageId, CONSUMER)) {
            return;
        }
        List<UUID> ids = orders.findIdsByTrip(p.tripId(), java.util.EnumSet.of(
                OrderStatus.PENDING, OrderStatus.RESERVED, OrderStatus.CONFIRMED));
        int cancelled = 0;
        int refunds = 0;
        for (UUID id : ids) {
            PurchaseOrder o = lock(id);
            if (o == null) {
                continue;
            }
            switch (o.getStatus()) {
                case PENDING, RESERVED -> {
                    transitions.cancel(o, "TRIP_CANCELLED", "catalog-service");
                    cancelled++;
                }
                case CONFIRMED -> {
                    transitions.requestRefund(o, o.getTotalAmount(), "TRIP_CANCELLED", "catalog-service");
                    refunds++;
                }
                default -> { }
            }
        }
        log.info("Рейс {} отменён: заказов отменено {}, возвратов запрошено {}", p.tripId(), cancelled, refunds);
    }

    // ---------- внутренние методы ----------

    private void confirm(PurchaseOrder o) {
        List<Ticket> list = tickets.findByOrderIdOrderByCarriageNumberAscSeatNumberAsc(o.getId());
        Instant now = Instant.now();
        for (Ticket t : list) {
            t.setTicketNumber(nextTicketNumber());
            t.setBarcodeToken(newBarcode());
            t.setStatus(TicketStatus.ISSUED);
            t.setIssuedAt(now);
        }
        tickets.saveAll(list);
        o.setExpiresAt(null);
        transitions.move(o, OrderStatus.CONFIRMED, "оплата получена, билеты выпущены", PAYMENT);
        events.confirmed(o, list);
    }

    /** BY + ггммдд (по Минску) + 8 цифр из последовательности. */
    private String nextTicketNumber() {
        return jdbc.queryForObject("""
                SELECT 'BY' || to_char(now() AT TIME ZONE 'Europe/Minsk', 'YYMMDD')
                            || to_char(nextval('ticket_number_seq'), 'FM00000000')
                """, Map.of(), String.class);
    }

    private String newBarcode() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);   // 64 символа
    }

    private PurchaseOrder lock(UUID orderId) {
        PurchaseOrder o = orders.findForUpdate(orderId).orElse(null);
        if (o == null) {
            log.warn("Событие для неизвестного заказа {}: пропущено", orderId);
        }
        return o;
    }

    private UUID requireOrderId(UUID orderId) {
        if (orderId == null) {
            throw new IllegalArgumentException("В событии нет orderId");
        }
        return orderId;
    }
}

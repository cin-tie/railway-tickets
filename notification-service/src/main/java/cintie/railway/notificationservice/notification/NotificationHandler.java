package cintie.railway.notificationservice.notification;

import java.time.Instant;
import java.util.UUID;
import java.util.regex.Pattern;

import cintie.railway.notificationservice.common.Idempotency;
import cintie.railway.notificationservice.events.NotificationMessages;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationHandler {

    private static final String CONSUMER = "notification-events";
    /** Простая проверка адреса. Пробелы и переводы строк запрещены: так в заголовок письма не вставить лишнее. */
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@<>\",;]+@[^\\s@<>\",;]+\\.[^\\s@<>\",;]+$");

    private final NamedParameterJdbcTemplate jdbc;
    private final Idempotency idem;

    @Transactional
    public void onConfirmed(String messageId, NotificationMessages.Confirmed p) {
        if (p == null || p.orderId() == null || p.tickets() == null || p.tickets().isEmpty()
                || blank(p.trainNumber()) || blank(p.fromStation()) || blank(p.toStation())) {
            throw new IllegalArgumentException("Некорректное событие order.confirmed: " + p);
        }
        String email = email(p.email());
        parseTime(p.departureAt());
        if (!idem.firstTime(messageId, CONSUMER)) {
            return;
        }
        store(NotificationKind.ORDER_CONFIRMED, p.orderId(), email, EmailTexts.confirmed(p));
    }

    @Transactional
    public void onCancelled(String messageId, NotificationMessages.Cancelled p) {
        if (p == null || p.orderId() == null) {
            throw new IllegalArgumentException("Некорректное событие order.cancelled: " + p);
        }
        String email = email(p.email());
        if (!idem.firstTime(messageId, CONSUMER)) {
            return;
        }
        store(NotificationKind.ORDER_CANCELLED, p.orderId(), email, EmailTexts.cancelled(p));
    }

    @Transactional
    public void onRefunded(String messageId, NotificationMessages.Refunded p) {
        if (p == null || p.orderId() == null || p.amount() == null || p.amount().signum() <= 0) {
            throw new IllegalArgumentException("Некорректное событие order.refunded: " + p);
        }
        String email = email(p.email());
        if (!idem.firstTime(messageId, CONSUMER)) {
            return;
        }
        store(NotificationKind.ORDER_REFUNDED, p.orderId(), email, EmailTexts.refunded(p));
    }

    private void store(NotificationKind kind, UUID orderId, String email, EmailTexts.Mail mail) {
        // тема не должна содержать переводов строк (инъекция заголовков) и должна помещаться в колонку
        String subject = mail.subject().replaceAll("[\\r\\n]+", " ").trim();
        subject = subject.substring(0, Math.min(300, subject.length()));

        int inserted = jdbc.update("""
                INSERT INTO notification (id, order_id, kind, recipient, subject, body, status, next_attempt_at)
                VALUES (:id, :order, :kind, :recipient, :subject, :body, 'PENDING', now())
                ON CONFLICT (order_id, kind) DO NOTHING
                """, new MapSqlParameterSource()
                .addValue("id", UUID.randomUUID())
                .addValue("order", orderId)
                .addValue("kind", kind.name())
                .addValue("recipient", email)
                .addValue("subject", subject)
                .addValue("body", mail.body()));
        if (inserted == 0) {
            log.info("Письмо {} по заказу {} уже запланировано, повтор пропущен", kind, orderId);
        } else {
            log.info("Письмо {} по заказу {} поставлено в очередь отправки ({})", kind, orderId, email);
        }
    }

    private String email(String raw) {
        String value = raw == null ? "" : raw.trim();
        if (value.length() > 200 || !EMAIL.matcher(value).matches()) {
            throw new IllegalArgumentException("В событии нет корректного email получателя: '" + raw + "'");
        }
        return value;
    }

    private void parseTime(String iso) {
        try {
            Instant.parse(iso);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Некорректное время отправления: '" + iso + "'");
        }
    }

    private boolean blank(String s) {
        return s == null || s.isBlank();
    }
}

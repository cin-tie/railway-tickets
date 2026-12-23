package cintie.railway.notificationservice.notification;

import java.lang.management.ManagementFactory;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import cintie.railway.notificationservice.config.NotificationProperties;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationSender {

    private record Claimed(UUID id, String recipient, String subject, String body, int attempts) {}

    /** Кто отправил: pid@имя-хоста. По этому значению видно, как работа делится между экземплярами. */
    private static final String NODE = ManagementFactory.getRuntimeMXBean().getName();

    private final NamedParameterJdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final JavaMailSender mail;
    private final NotificationProperties props;
    private final MeterRegistry meters;

    @Scheduled(fixedDelayString = "${railway.notification.poll-ms:2000}")
    public void sendDue() {
        // 1. короткая транзакция: забрать письма и «арендовать» их; SMTP здесь не участвует
        List<Claimed> batch = tx.execute(status -> claim());
        if (batch == null || batch.isEmpty()) {
            return;
        }
        // 2. отправка вне транзакции: медленный SMTP не держит соединение с БД
        for (Claimed c : batch) {
            deliver(c);
        }
    }

    /**
     * Берёт письма, которым пора уходить, и сразу сдвигает им время следующей попытки на lease-seconds.
     * Если экземпляр упадёт посреди отправки, письмо снова станет доступным через это время.
     * SKIP LOCKED: письма, которые уже взял другой экземпляр, пропускаются.
     */
    private List<Claimed> claim() {
        return jdbc.query("""
                UPDATE notification n
                SET attempts = n.attempts + 1,
                    next_attempt_at = now() + make_interval(secs => :lease)
                WHERE n.id IN (
                    SELECT id FROM notification
                    WHERE status = 'PENDING' AND next_attempt_at <= now()
                    ORDER BY created_at
                    LIMIT :batch
                    FOR UPDATE SKIP LOCKED)
                RETURNING n.id, n.recipient, n.subject, n.body, n.attempts
                """,
                new MapSqlParameterSource()
                        .addValue("lease", (double) props.leaseSeconds())
                        .addValue("batch", props.batchSize()),
                (rs, i) -> new Claimed(rs.getObject("id", UUID.class), rs.getString("recipient"),
                        rs.getString("subject"), rs.getString("body"), rs.getInt("attempts")));
    }

    private void deliver(Claimed c) {
        String error = null;
        try {
            send(c);
        } catch (Exception e) {
            error = shorten(e);
        }

        if (error == null) {
            jdbc.update("""
                    UPDATE notification SET status = 'SENT', sent_at = now(), error = NULL, sent_by = :node
                    WHERE id = :id
                    """, Map.of("id", c.id(), "node", NODE));
            meters.counter("railway.notifications", "result", "sent").increment();
            log.info("Письмо {} отправлено: {} (попытка {})", c.id(), c.recipient(), c.attempts());
            return;
        }

        boolean last = c.attempts() >= props.maxAttempts();
        // пауза удваивается: base, 2·base, 4·base ...
        double delay = props.retryBaseSeconds() * (double) (1L << Math.min(c.attempts() - 1, 10));
        jdbc.update("""
                UPDATE notification
                SET status = :status, error = :error, next_attempt_at = now() + make_interval(secs => :delay)
                WHERE id = :id
                """, new MapSqlParameterSource()
                .addValue("status", last ? NotificationStatus.FAILED.name() : NotificationStatus.PENDING.name())
                .addValue("error", error)
                .addValue("delay", delay)
                .addValue("id", c.id()));
        meters.counter("railway.notifications", "result", last ? "failed" : "retry").increment();
        if (last) {
            log.error("Письмо {} не отправлено после {} попыток: {}", c.id(), c.attempts(), error);
        } else {
            log.warn("Письмо {}: попытка {} не удалась ({}), повтор через {} с", c.id(), c.attempts(), error, (long) delay);
        }
    }

    private void send(Claimed c) throws Exception {
        MimeMessage message = mail.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
        helper.setFrom(props.from());
        helper.setTo(c.recipient());
        helper.setSubject(c.subject());
        helper.setText(c.body(), false);
        mail.send(message);
    }

    private String shorten(Exception e) {
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String text = e.getClass().getSimpleName() + ": " + root.getClass().getSimpleName() + ": " + root.getMessage();
        return text.substring(0, Math.min(500, text.length()));
    }
}

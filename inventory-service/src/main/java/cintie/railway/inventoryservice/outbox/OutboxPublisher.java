package cintie.railway.inventoryservice.outbox;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import cintie.railway.inventoryservice.events.Events;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxPublisher {

    private static final int BATCH_SIZE = 100;
    private static final long CONFIRM_TIMEOUT_MS = 5_000;

    private record Row(UUID id, String routingKey, String payload) {}

    private final NamedParameterJdbcTemplate jdbc;
    private final RabbitTemplate rabbit;

    /**
     * Раз в секунду отправляет накопившиеся события.
     * SKIP LOCKED: если запущено несколько экземпляров каталога, строки, взятые одним, другой пропускает.
     */
    @Scheduled(fixedDelayString = "${railway.outbox.poll-ms:1000}")
    @Transactional
    public void publishPending() {
        List<Row> rows = jdbc.query("""
                SELECT id, routing_key, CAST(payload AS text) AS payload
                FROM outbox
                WHERE published_at IS NULL
                ORDER BY created_at, id
                LIMIT %d
                FOR UPDATE SKIP LOCKED
                """.formatted(BATCH_SIZE), Map.of(),
                (rs, i) -> new Row(rs.getObject("id", UUID.class),
                        rs.getString("routing_key"), rs.getString("payload")));
        if (rows.isEmpty()) {
            return;
        }

        try {
            // одна пачка на одном канале: отправляем всё и один раз ждём подтверждения брокера
            rabbit.invoke(ops -> {
                for (Row r : rows) {
                    ops.send(Events.EXCHANGE, r.routingKey(), message(r));
                }
                ops.waitForConfirmsOrDie(CONFIRM_TIMEOUT_MS);
                return null;
            });
        } catch (Exception e) {
            // события остаются в таблице и будут отправлены при следующем запуске
            log.warn("RabbitMQ недоступен или не подтвердил {} событий: {}", rows.size(), e.getMessage());
            return;
        }

        jdbc.update("UPDATE outbox SET published_at = now() WHERE id IN (:ids)",
                Map.of("ids", rows.stream().map(Row::id).toList()));
        log.info("Опубликовано событий: {}", rows.size());
    }

    /** Раз в сутки удаляет события, отправленные больше недели назад. */
    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void cleanup() {
        int n = jdbc.update("DELETE FROM outbox WHERE published_at < now() - INTERVAL '7 days'", Map.of());
        if (n > 0) {
            log.info("Очищено старых записей outbox: {}", n);
        }
    }

    private Message message(Row r) {
        return MessageBuilder.withBody(r.payload().getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setContentEncoding("UTF-8")
                .setMessageId(r.id().toString())
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)   // переживёт перезапуск брокера
                .build();
    }
}

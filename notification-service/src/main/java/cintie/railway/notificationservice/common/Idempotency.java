package cintie.railway.notificationservice.common;

import java.util.Map;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class Idempotency {

    private final NamedParameterJdbcTemplate jdbc;

    /**
     * true, если сообщение видим впервые. Запись делается в транзакции обработчика:
     * при ошибке откатится вместе с ней, и повторная доставка обработается заново.
     * Нет или битый messageId: исключение, сообщение уйдёт в DLQ.
     */
    public boolean firstTime(String messageId, String consumer) {
        UUID id = UUID.fromString(messageId);
        int inserted = jdbc.update("""
                INSERT INTO processed_message (message_id, consumer) VALUES (:id, :consumer)
                ON CONFLICT DO NOTHING
                """, Map.of("id", id, "consumer", consumer));
        if (inserted == 0) {
            log.info("Пропущен дубликат сообщения {} ({})", id, consumer);
            return false;
        }
        return true;
    }
}

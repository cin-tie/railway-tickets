package cintie.railway.inventoryservice.outbox;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import cintie.railway.inventoryservice.common.Json;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OutboxService {

    private final NamedParameterJdbcTemplate jdbc;
    private final Json json;

    /**
     * Кладёт событие в таблицу outbox в ТЕКУЩЕЙ транзакции.
     * MANDATORY: если вызвать без транзакции, будет ошибка. Так нельзя случайно записать событие
     * отдельно от изменения данных, ради чего всё и затевалось.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public UUID add(String routingKey, Object payload) {
        UUID id = UUID.randomUUID();

        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("messageId", id.toString());
        envelope.put("type", routingKey);
        envelope.put("occurredAt", Instant.now().toString());
        envelope.put("payload", payload);

        jdbc.update("""
                INSERT INTO outbox (id, routing_key, payload)
                VALUES (:id, :routingKey, CAST(:payload AS jsonb))
                """,
                new MapSqlParameterSource()
                        .addValue("id", id)
                        .addValue("routingKey", routingKey)
                        .addValue("payload", json.write(envelope)));
        return id;
    }
}

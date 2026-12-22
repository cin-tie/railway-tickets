package cintie.railway.inventoryservice.events;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class TripEventHandler {

    private static final String CONSUMER = "trip-events";

    private final NamedParameterJdbcTemplate jdbc;

    /** Рейс создан в каталоге: заводим его копию и состав. Повторная обработка безопасна. */
    @Transactional
    public void onScheduled(TripMessages.ScheduledEvent event) {
        TripMessages.ScheduledPayload p = event.payload();
        if (p == null || p.tripId() == null || p.stopsCount() < 2 || p.departureAt() == null
                || p.carriages() == null || p.carriages().isEmpty()) {
            throw new IllegalArgumentException("Некорректное событие trip.scheduled: " + event);
        }
        if (!firstTime(event.messageId())) {
            return;
        }

        OffsetDateTime departure = Instant.parse(p.departureAt()).atOffset(ZoneOffset.UTC);

        // Если отмена пришла раньше (порядок не гарантирован), рейс сразу создаётся закрытым.
        // При повторном событии обновляем данные рейса, но статус не трогаем.
        jdbc.update("""
                INSERT INTO trip_inventory (trip_id, stops_count, departure_at, status)
                VALUES (:id, :stops, :departure,
                        CASE WHEN EXISTS (SELECT 1 FROM closed_trip c WHERE c.trip_id = :id)
                             THEN 'CLOSED' ELSE 'OPEN' END)
                ON CONFLICT (trip_id) DO UPDATE
                   SET stops_count = EXCLUDED.stops_count, departure_at = EXCLUDED.departure_at
                """,
                new MapSqlParameterSource()
                        .addValue("id", p.tripId())
                        .addValue("stops", p.stopsCount())
                        .addValue("departure", departure));

        // Состав рейса не меняется после создания, поэтому существующие вагоны не трогаем
        SqlParameterSource[] wagons = p.carriages().stream()
                .map(c -> new MapSqlParameterSource()
                        .addValue("trip", p.tripId())
                        .addValue("num", c.carriageNumber())
                        .addValue("type", c.carriageType())
                        .addValue("seats", c.seatsCount()))
                .toArray(SqlParameterSource[]::new);
        jdbc.batchUpdate("""
                INSERT INTO trip_carriage (trip_id, carriage_number, carriage_type, seats_count)
                VALUES (:trip, :num, :type, :seats)
                ON CONFLICT (trip_id, carriage_number) DO NOTHING
                """, wagons);

        log.info("Рейс {} принят: остановок {}, вагонов {}", p.tripId(), p.stopsCount(), p.carriages().size());
    }

    /** Рейс отменён: закрываем продажу. Для неизвестного рейса запоминаем отмену на случай опоздавшего trip.scheduled. */
    @Transactional
    public void onCancelled(TripMessages.CancelledEvent event) {
        if (event.payload() == null || event.payload().tripId() == null) {
            throw new IllegalArgumentException("Некорректное событие trip.cancelled: " + event);
        }
        if (!firstTime(event.messageId())) {
            return;
        }
        Long tripId = event.payload().tripId();
        Map<String, Object> params = Map.of("id", tripId);

        int closed = jdbc.update("UPDATE trip_inventory SET status = 'CLOSED' WHERE trip_id = :id", params);
        jdbc.update("INSERT INTO closed_trip (trip_id) VALUES (:id) ON CONFLICT DO NOTHING", params);

        log.info("Рейс {} закрыт для продаж{}", tripId, closed == 0 ? " (рейс ещё неизвестен, отмена запомнена)" : "");
    }

    /**
     * Идемпотентность: пытаемся записать messageId. Если он уже есть, сообщение дубликат.
     * Запись делается в той же транзакции, что и обработка: при ошибке откатится вместе с ней.
     */
    private boolean firstTime(String messageId) {
        UUID id = UUID.fromString(messageId);   // нет или битый messageId: исключение, сообщение уйдёт в DLQ
        int inserted = jdbc.update("""
                INSERT INTO processed_message (message_id, consumer) VALUES (:id, :consumer)
                ON CONFLICT DO NOTHING
                """, Map.of("id", id, "consumer", CONSUMER));
        if (inserted == 0) {
            log.info("Пропущен дубликат сообщения {}", id);
            return false;
        }
        return true;
    }
}

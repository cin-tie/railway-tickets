package cintie.railway.inventoryservice.events;

import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import cintie.railway.inventoryservice.common.Idempotency;
import cintie.railway.inventoryservice.outbox.OutboxService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderEventHandler {

    private static final String CONSUMER = "order-events";
    private static final int MAX_SEATS = 20;

    private final NamedParameterJdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final Idempotency idem;
    private final OutboxService outbox;

    /**
     * Бронирование всех мест заказа одной транзакцией. Если хоть одно место занято, ограничение БД
     * (exclusion constraint) откатывает всё, а отказ публикуется отдельной транзакцией.
     */
    public void onCreated(String messageId, OrderMessages.Created p) {
        checkShape(p);
        try {
            tx.executeWithoutResult(status -> reserve(messageId, p));
        } catch (DataAccessException e) {
            if (!isExclusionViolation(e)) {
                throw e;   // другие сбои: повтор, затем DLQ
            }
            tx.executeWithoutResult(status -> {
                if (idem.firstTime(messageId, CONSUMER)) {
                    outbox.add(Events.SEATS_REJECTED, Map.of("orderId", p.orderId(), "reason", "SEATS_TAKEN"));
                    log.info("Заказ {}: места заняты, брони не созданы", p.orderId());
                }
            });
        }
    }

    /** Заказ оплачен: удерживаемые места становятся проданными, срок удержания снимается. */
    public void onConfirmed(String messageId, OrderMessages.OrderRef p) {
        UUID orderId = requireOrderId(p);
        tx.executeWithoutResult(status -> {
            if (!idem.firstTime(messageId, CONSUMER)) {
                return;
            }
            int n = jdbc.update("""
                    UPDATE seat_reservation SET status = 'CONFIRMED', expires_at = NULL, updated_at = now()
                    WHERE order_id = :id AND status = 'HELD'
                    """, Map.of("id", orderId));
            if (n == 0) {
                log.warn("order.confirmed: у заказа {} нет удерживаемых броней (возможно, уже подтверждены)", orderId);
            } else {
                log.info("Заказ {}: подтверждено мест {}", orderId, n);
            }
        });
    }

    /** Отмена или возврат: места освобождаются, заказ запоминается как закрытый. */
    public void onReleased(String messageId, OrderMessages.OrderRef p, String reason) {
        UUID orderId = requireOrderId(p);
        tx.executeWithoutResult(status -> {
            if (!idem.firstTime(messageId, CONSUMER)) {
                return;
            }
            int n = jdbc.update("""
                    UPDATE seat_reservation
                    SET status = 'RELEASED', release_reason = :reason, expires_at = NULL, updated_at = now()
                    WHERE order_id = :id AND status IN ('HELD', 'CONFIRMED')
                    """, Map.of("id", orderId, "reason", reason));
            jdbc.update("INSERT INTO cancelled_order (order_id) VALUES (:id) ON CONFLICT DO NOTHING",
                    Map.of("id", orderId));
            log.info("Заказ {}: освобождено мест {} ({})", orderId, n, reason);
        });
    }

    // ---------- бронирование ----------

    private void reserve(String messageId, OrderMessages.Created p) {
        if (!idem.firstTime(messageId, CONSUMER)) {
            return;
        }
        if (Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM cancelled_order WHERE order_id = :id)",
                Map.of("id", p.orderId()), Boolean.class))) {
            log.info("Заказ {} уже отменён: брони не создаются", p.orderId());
            return;
        }

        String problem = validate(p);
        if (problem != null) {
            outbox.add(Events.SEATS_REJECTED, Map.of("orderId", p.orderId(), "reason", problem));
            log.info("Заказ {} отклонён: {}", p.orderId(), problem);
            return;
        }

        int hold = p.holdMinutes() == null ? 10 : Math.min(Math.max(p.holdMinutes(), 1), 60);
        OffsetDateTime expires = OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(hold);

        // места берём в одном и том же порядке: два заказа с общими местами не заблокируют друг друга намертво
        List<OrderMessages.Seat> seats = p.seats().stream()
                .sorted(Comparator.comparingInt(OrderMessages.Seat::carriage)
                        .thenComparingInt(OrderMessages.Seat::seat))
                .toList();
        for (OrderMessages.Seat s : seats) {
            jdbc.update("""
                    INSERT INTO seat_reservation
                        (id, order_id, trip_id, carriage_number, seat_number, from_order, to_order, status, expires_at)
                    VALUES (:id, :order, :trip, :carriage, :seat, :from, :to, 'HELD', :expires)
                    """, new MapSqlParameterSource()
                    .addValue("id", UUID.randomUUID())
                    .addValue("order", p.orderId())
                    .addValue("trip", p.tripId())
                    .addValue("carriage", s.carriage())
                    .addValue("seat", s.seat())
                    .addValue("from", p.fromOrder())
                    .addValue("to", p.toOrder())
                    .addValue("expires", expires));
        }
        outbox.add(Events.SEATS_RESERVED, Map.of("orderId", p.orderId(), "tripId", p.tripId(),
                "expiresAt", expires.toInstant().toString()));
        log.info("Заказ {}: удержано мест {} до {}", p.orderId(), seats.size(), expires);
    }

    /** Что БД проверить не может: рейс известен и открыт, участок и места существуют. Null значит «всё в порядке». */
    private String validate(OrderMessages.Created p) {
        List<Map<String, Object>> trips = jdbc.queryForList(
                "SELECT stops_count, status FROM trip_inventory WHERE trip_id = :id", Map.of("id", p.tripId()));
        if (trips.isEmpty()) {
            return "TRIP_UNKNOWN";
        }
        if ("CLOSED".equals(trips.get(0).get("status"))) {
            return "TRIP_CLOSED";
        }
        int stops = ((Number) trips.get(0).get("stops_count")).intValue();
        if (p.fromOrder() < 1 || p.toOrder() > stops || p.fromOrder() >= p.toOrder()) {
            return "INVALID_SEGMENT";
        }

        Map<Integer, Integer> seatsInCarriage = jdbc.query("""
                SELECT carriage_number, seats_count FROM trip_carriage WHERE trip_id = :id
                """, Map.of("id", p.tripId()), (rs, i) -> new int[] {rs.getInt(1), rs.getInt(2)})
                .stream().collect(Collectors.toMap(a -> a[0], a -> a[1]));

        Set<String> seen = new HashSet<>();
        for (OrderMessages.Seat s : p.seats()) {
            Integer count = seatsInCarriage.get(s.carriage());
            if (count == null || s.seat() < 1 || s.seat() > count || !seen.add(s.carriage() + "/" + s.seat())) {
                return "INVALID_SEAT";
            }
        }
        return null;
    }

    private void checkShape(OrderMessages.Created p) {
        if (p == null || p.orderId() == null || p.tripId() == null || p.fromOrder() == null || p.toOrder() == null
                || p.seats() == null || p.seats().isEmpty() || p.seats().size() > MAX_SEATS) {
            throw new IllegalArgumentException("Некорректное событие order.created: " + p);
        }
    }

    private UUID requireOrderId(OrderMessages.OrderRef p) {
        if (p == null || p.orderId() == null) {
            throw new IllegalArgumentException("В событии нет orderId");
        }
        return p.orderId();
    }

    /** SQLSTATE 23P01: сработало ограничение EXCLUDE (место уже занято на пересекающемся участке). */
    private static boolean isExclusionViolation(Throwable t) {
        for (Throwable c = t; c != null; c = c.getCause()) {
            if (c instanceof SQLException sql && "23P01".equals(sql.getSQLState())) {
                return true;
            }
        }
        return false;
    }
}

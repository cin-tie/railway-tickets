package cintie.railway.inventoryservice.seat;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import cintie.railway.inventoryservice.common.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class SeatService {

    private record TripRow(long tripId, int stopsCount, OffsetDateTime departureAt, String status) {}

    private record CarriageRow(int number, String type, int seats) {}

    private final NamedParameterJdbcTemplate jdbc;

    public SeatDto.SeatMap seatMap(long tripId, int from, int to) {
        TripRow trip = findTrip(tripId).orElseThrow(() -> ApiException.notFound("Рейс", tripId));
        return buildSeatMap(trip, from, to);
    }

    public SeatDto.Availability availability(long tripId, int from, int to) {
        return toAvailability(seatMap(tripId, from, to));
    }

    /** Для агрегации в шлюзах: неизвестные рейсы пропускаются, а не валят весь запрос. */
    public List<SeatDto.Availability> batch(List<SeatDto.BatchItem> items) {
        List<SeatDto.Availability> result = new ArrayList<>();
        for (SeatDto.BatchItem item : items) {
            Optional<TripRow> trip = findTrip(item.tripId());
            if (trip.isPresent()) {
                result.add(toAvailability(buildSeatMap(trip.get(), item.from(), item.to())));
            }
        }
        return result;
    }

    public List<SeatDto.ReservationView> reservations(UUID orderId) {
        return jdbc.query("""
                SELECT id, trip_id, carriage_number, seat_number, from_order, to_order,
                       status, release_reason, expires_at
                FROM seat_reservation WHERE order_id = :orderId
                ORDER BY carriage_number, seat_number, from_order
                """, Map.of("orderId", orderId),
                (rs, i) -> new SeatDto.ReservationView(
                        rs.getObject("id", UUID.class), rs.getLong("trip_id"),
                        rs.getInt("carriage_number"), rs.getInt("seat_number"),
                        rs.getInt("from_order"), rs.getInt("to_order"),
                        rs.getString("status"), rs.getString("release_reason"),
                        rs.getObject("expires_at", OffsetDateTime.class)));
    }

    // ---------- внутренние методы ----------

    private Optional<TripRow> findTrip(long tripId) {
        return jdbc.query("""
                SELECT trip_id, stops_count, departure_at, status
                FROM trip_inventory WHERE trip_id = :id
                """, Map.of("id", tripId),
                (rs, i) -> new TripRow(rs.getLong("trip_id"), rs.getInt("stops_count"),
                        rs.getObject("departure_at", OffsetDateTime.class), rs.getString("status")))
                .stream().findFirst();
    }

    private SeatDto.SeatMap buildSeatMap(TripRow trip, int from, int to) {
        if (from < 1 || to > trip.stopsCount() || from >= to) {
            throw ApiException.unprocessable("Участок задан неверно: у рейса " + trip.stopsCount()
                    + " остановок, нужно 1 <= from < to <= " + trip.stopsCount());
        }

        List<CarriageRow> carriages = jdbc.query("""
                SELECT carriage_number, carriage_type, seats_count
                FROM trip_carriage WHERE trip_id = :id ORDER BY carriage_number
                """, Map.of("id", trip.tripId()),
                (rs, i) -> new CarriageRow(rs.getInt(1), rs.getString(2), rs.getInt(3)));

        // занято всё, что пересекается с запрашиваемым участком; DISTINCT, потому что место
        // может быть продано двумя соседними участками, которые оба попадают в запрос
        Map<Integer, List<Integer>> occupied = jdbc.query("""
                SELECT DISTINCT carriage_number, seat_number
                FROM seat_reservation
                WHERE trip_id = :id AND status IN ('HELD','CONFIRMED')
                  AND from_order < :to AND to_order > :from
                ORDER BY carriage_number, seat_number
                """, new MapSqlParameterSource().addValue("id", trip.tripId())
                        .addValue("from", from).addValue("to", to),
                (rs, i) -> new int[] {rs.getInt(1), rs.getInt(2)})
                .stream().collect(Collectors.groupingBy(a -> a[0],
                        Collectors.mapping(a -> a[1], Collectors.toList())));

        List<SeatDto.CarriageSeats> views = carriages.stream().map(c -> {
            List<Integer> busy = occupied.getOrDefault(c.number(), List.of());
            return new SeatDto.CarriageSeats(c.number(), c.type(), c.seats(), c.seats() - busy.size(), busy);
        }).toList();

        int total = views.stream().mapToInt(SeatDto.CarriageSeats::seatsCount).sum();
        int free = views.stream().mapToInt(SeatDto.CarriageSeats::freeCount).sum();
        return new SeatDto.SeatMap(trip.tripId(), trip.status(), from, to, trip.departureAt(), total, free, views);
    }

    private SeatDto.Availability toAvailability(SeatDto.SeatMap map) {
        Map<String, int[]> byType = new LinkedHashMap<>();   // тип -> [всего, свободно]
        for (SeatDto.CarriageSeats c : map.carriages()) {
            int[] sum = byType.computeIfAbsent(c.carriageType(), k -> new int[2]);
            sum[0] += c.seatsCount();
            sum[1] += c.freeCount();
        }
        List<SeatDto.TypeAvailability> types = byType.entrySet().stream()
                .map(e -> new SeatDto.TypeAvailability(e.getKey(), e.getValue()[0], e.getValue()[1]))
                .toList();
        return new SeatDto.Availability(map.tripId(), map.status(), map.fromOrder(), map.toOrder(),
                map.totalSeats(), map.freeSeats(), types);
    }
}

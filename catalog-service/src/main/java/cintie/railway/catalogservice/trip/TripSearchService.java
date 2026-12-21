package cintie.railway.catalogservice.trip;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import cintie.railway.catalogservice.common.ApiException;
import cintie.railway.catalogservice.common.StationRef;
import cintie.railway.catalogservice.config.RailwayProperties;
import cintie.railway.catalogservice.fare.PricingService;
import cintie.railway.catalogservice.station.StationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class TripSearchService {

    /**
     * Рейсы, у которых обе станции есть на маршруте, посадка раньше высадки, а отправление со станции посадки
     * приходится на указанные МЕСТНЫЕ сутки этой станции и попадает в окно продаж.
     */
    private static final String SQL = """
            SELECT t.id AS trip_id, r.id AS route_id, r.code AS route_code,
                   tr.number AS train_number, tr.name AS train_name,
                   sa.code AS from_code, sa.name AS from_name, sa.timezone AS from_tz,
                   sb.code AS to_code,   sb.name AS to_name,   sb.timezone AS to_tz,
                   t.departure_at + make_interval(mins => a.departure_offset_min) AS departs,
                   t.departure_at + make_interval(mins => b.arrival_offset_min)   AS arrives,
                   a.stop_order AS from_order, b.stop_order AS to_order,
                   b.distance_km - a.distance_km AS distance_km
            FROM trip t
            JOIN route r        ON r.id = t.route_id
            JOIN train tr       ON tr.id = r.train_id
            JOIN route_stop a   ON a.route_id = r.id
            JOIN station sa     ON sa.id = a.station_id AND sa.code = :fromCode
            JOIN route_stop b   ON b.route_id = r.id AND b.stop_order > a.stop_order
            JOIN station sb     ON sb.id = b.station_id AND sb.code = :toCode
            WHERE t.status = 'SCHEDULED'
              AND t.departure_at + make_interval(mins => a.departure_offset_min)
                  >= (CAST(:day AS timestamp) AT TIME ZONE sa.timezone)
              AND t.departure_at + make_interval(mins => a.departure_offset_min)
                  <  ((CAST(:day AS timestamp) + INTERVAL '1 day') AT TIME ZONE sa.timezone)
              AND t.departure_at + make_interval(mins => a.departure_offset_min) >= :notBefore
              AND t.departure_at + make_interval(mins => a.departure_offset_min) <= :notAfter
            ORDER BY departs
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final StationRepository stations;
    private final PricingService pricing;
    private final RailwayProperties props;

    public List<TripDto.SearchResult> search(String from, String to, LocalDate date) {
        if (from.equals(to)) {
            throw ApiException.unprocessable("Станции отправления и прибытия совпадают");
        }
        for (String code : List.of(from, to)) {
            if (!stations.existsByCode(code)) {
                throw ApiException.unprocessable("Неизвестная станция: " + code);
            }
        }

        RailwayProperties.Sales sales = props.sales();
        Instant now = Instant.now();
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("fromCode", from)
                .addValue("toCode", to)
                .addValue("day", date)
                // JDBC-драйвер PostgreSQL не принимает Instant, поэтому передаём OffsetDateTime
                .addValue("notBefore", utc(now.plus(Duration.ofMinutes(sales.closeMinutesBeforeDeparture()))))
                .addValue("notAfter", utc(now.plus(Duration.ofDays(sales.openDaysAhead()))));

        return jdbc.query(SQL, params, (rs, i) -> map(rs));
    }

    private TripDto.SearchResult map(ResultSet rs) throws SQLException {
        ZoneId fromZone = ZoneId.of(rs.getString("from_tz"));
        ZoneId toZone = ZoneId.of(rs.getString("to_tz"));
        Instant departs = rs.getObject("departs", OffsetDateTime.class).toInstant();
        Instant arrives = rs.getObject("arrives", OffsetDateTime.class).toInstant();
        int km = rs.getInt("distance_km");

        // тариф действует на дату отправления со станции посадки по местному календарю
        LocalDate fareDate = departs.atZone(fromZone).toLocalDate();

        return new TripDto.SearchResult(
                rs.getLong("trip_id"), rs.getString("route_code"),
                rs.getString("train_number"), rs.getString("train_name"),
                new StationRef(rs.getString("from_code"), rs.getString("from_name")),
                new StationRef(rs.getString("to_code"), rs.getString("to_name")),
                rs.getInt("from_order"), rs.getInt("to_order"),
                departs.atZone(fromZone).toOffsetDateTime(),
                arrives.atZone(toZone).toOffsetDateTime(),
                km, pricing.adultPrices(rs.getLong("route_id"), fareDate, km));
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}

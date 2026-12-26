package cintie.railway.orderservice.stats;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import cintie.railway.orderservice.common.ApiException;
import cintie.railway.orderservice.config.RailwayProperties;
import cintie.railway.orderservice.order.OrderStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class StatsService {

    private static final int MAX_DAYS = 366;

    /** Заказы, по которым деньги получены (и, возможно, частично возвращены). */
    private static final String PAID = "('CONFIRMED','REFUND_PENDING','REFUNDED')";

    /** Выручка заказа: сумма минус возврат. */
    private static final String NET = "(total_amount - coalesce(refund_amount, 0))";

    private final NamedParameterJdbcTemplate jdbc;
    private final RailwayProperties props;

    /** Период включает обе даты и считается по местным суткам (Минск). По умолчанию последние 30 дней. */
    public StatsDto.Response stats(LocalDate from, LocalDate to) {
        LocalDate toDate = to != null ? to : LocalDate.now(props.zoneId());
        LocalDate fromDate = from != null ? from : toDate.minusDays(29);
        if (toDate.isBefore(fromDate)) {
            throw ApiException.unprocessable("Конец периода раньше начала");
        }
        if (ChronoUnit.DAYS.between(fromDate, toDate) > MAX_DAYS) {
            throw ApiException.unprocessable("Период не должен превышать " + MAX_DAYS + " дней");
        }

        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("start", fromDate.atStartOfDay(props.zoneId()).toInstant().atOffset(ZoneOffset.UTC))
                .addValue("end", toDate.plusDays(1).atStartOfDay(props.zoneId()).toInstant().atOffset(ZoneOffset.UTC));
        String period = " created_at >= :start AND created_at < :end ";

        // все статусы присутствуют в ответе, даже с нулём: клиенту не нужно угадывать отсутствующие ключи
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (OrderStatus s : OrderStatus.values()) {
            byStatus.put(s.name(), 0L);
        }
        jdbc.query("SELECT status, count(*) AS n FROM orders WHERE" + period + "GROUP BY status", p,
                rs -> {
                    byStatus.put(rs.getString("status"), rs.getLong("n"));
                });
        long total = byStatus.values().stream().mapToLong(Long::longValue).sum();

        List<StatsDto.DayRevenue> days = jdbc.query("""
                SELECT (created_at AT TIME ZONE 'Europe/Minsk')::date AS day,
                       count(*) AS orders, sum(%s) AS revenue
                FROM orders WHERE %s AND status IN %s
                GROUP BY 1 ORDER BY 1
                """.formatted(NET, period, PAID), p,
                (rs, i) -> new StatsDto.DayRevenue(rs.getObject("day", LocalDate.class),
                        rs.getLong("orders"), rs.getBigDecimal("revenue")));
        BigDecimal revenue = days.stream().map(StatsDto.DayRevenue::revenue)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2);

        Long sold = jdbc.queryForObject("""
                SELECT count(*) FROM ticket t JOIN orders o ON o.id = t.order_id
                WHERE o.created_at >= :start AND o.created_at < :end
                  AND o.status = 'CONFIRMED' AND t.status = 'ISSUED'
                """, p, Long.class);

        List<StatsDto.RouteStat> routes = jdbc.query("""
                SELECT from_station_code, to_station_code, count(*) AS orders, sum(%s) AS revenue
                FROM orders WHERE %s AND status IN %s
                GROUP BY from_station_code, to_station_code
                ORDER BY revenue DESC, orders DESC LIMIT 5
                """.formatted(NET, period, PAID), p,
                (rs, i) -> new StatsDto.RouteStat(rs.getString("from_station_code"), rs.getString("to_station_code"),
                        rs.getLong("orders"), rs.getBigDecimal("revenue")));

        return new StatsDto.Response(fromDate, toDate, total, byStatus, revenue, sold == null ? 0 : sold, days, routes);
    }
}

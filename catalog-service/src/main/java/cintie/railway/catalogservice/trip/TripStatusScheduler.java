package cintie.railway.catalogservice.trip;

import java.util.Map;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class TripStatusScheduler {

    private final NamedParameterJdbcTemplate jdbc;

    /** Рейс прибыл на конечную станцию: SCHEDULED -> COMPLETED. Запрос идемпотентен, экземпляры не мешают друг другу. */
    @Scheduled(fixedDelay = 60_000)
    @Transactional
    public void completeFinished() {
        int n = jdbc.update("""
                UPDATE trip t SET status = 'COMPLETED'
                WHERE t.status = 'SCHEDULED'
                  AND t.departure_at + make_interval(mins => (
                        SELECT max(rs.arrival_offset_min) FROM route_stop rs WHERE rs.route_id = t.route_id
                      )) <= now()
                """, Map.of());
        if (n > 0) {
            log.info("Рейсов завершено: {}", n);
        }
    }
}

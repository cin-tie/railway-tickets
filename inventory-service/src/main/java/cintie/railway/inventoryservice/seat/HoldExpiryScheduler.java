package cintie.railway.inventoryservice.seat;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import cintie.railway.inventoryservice.events.Events;
import cintie.railway.inventoryservice.outbox.OutboxService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class HoldExpiryScheduler {

    private final NamedParameterJdbcTemplate jdbc;
    private final OutboxService outbox;

    /** Запас после дедлайна: order.confirmed, отправленный до дедлайна, должен успеть дойти. */
    @Value("${railway.hold.grace-seconds:30}")
    private double graceSeconds;

    /**
     * Освобождает брони, которые не подтвердили вовремя, и сообщает об этом заказам (seats.expired).
     * Один атомарный UPDATE ... RETURNING: при нескольких экземплярах сервиса строка достанется только одному.
     */
    @Scheduled(fixedDelayString = "${railway.hold.check-ms:30000}")
    @Transactional
    public void releaseExpired() {
        List<UUID> released = jdbc.queryForList("""
                UPDATE seat_reservation
                SET status = 'RELEASED', release_reason = 'EXPIRED', updated_at = now()
                WHERE status = 'HELD' AND expires_at < now() - make_interval(secs => :grace)
                RETURNING order_id
                """, Map.of("grace", graceSeconds), UUID.class);
        if (released.isEmpty()) {
            return;
        }
        for (UUID orderId : released.stream().distinct().toList()) {
            outbox.add(Events.SEATS_EXPIRED, Map.of("orderId", orderId));
        }
        log.info("Истекло броней: {}, заказов: {}", released.size(), released.stream().distinct().count());
    }
}

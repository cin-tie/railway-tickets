package cintie.railway.notificationservice.notification;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import cintie.railway.notificationservice.common.ApiException;
import cintie.railway.notificationservice.common.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class NotificationService {

    private static final ZoneId ZONE = ZoneId.of("Europe/Minsk");
    private static final String COLUMNS = """
            id, order_id, kind, recipient, subject, status, attempts, error, sent_by,
            created_at, sent_at, next_attempt_at""";

    private final NamedParameterJdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public PageResponse<NotificationDto.Response> list(UUID orderId, NotificationStatus status, int page, int size) {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        MapSqlParameterSource params = new MapSqlParameterSource();
        if (orderId != null) {
            where.append(" AND order_id = :orderId");
            params.addValue("orderId", orderId);
        }
        if (status != null) {
            where.append(" AND status = :status");
            params.addValue("status", status.name());
        }

        Long total = jdbc.queryForObject("SELECT count(*) FROM notification" + where, params, Long.class);
        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        params.addValue("limit", safeSize).addValue("offset", (long) safePage * safeSize);

        List<NotificationDto.Response> content = jdbc.query(
                "SELECT " + COLUMNS + " FROM notification" + where
                        + " ORDER BY created_at DESC, id LIMIT :limit OFFSET :offset",
                params, mapper(false));

        long totalElements = total == null ? 0 : total;
        return new PageResponse<>(content, safePage, safeSize, totalElements,
                (int) ((totalElements + safeSize - 1) / safeSize));
    }

    @Transactional(readOnly = true)
    public NotificationDto.Response get(UUID id) {
        return jdbc.query("SELECT " + COLUMNS + ", body FROM notification WHERE id = :id",
                        Map.of("id", id), mapper(true))
                .stream().findFirst().orElseThrow(() -> ApiException.notFound("Письмо", id));
    }

    /** Вернуть недоставленное письмо в очередь отправки: попытки обнуляются, отправка в ближайшие секунды. */
    public NotificationDto.Response retry(UUID id) {
        int updated = jdbc.update("""
                UPDATE notification
                SET status = 'PENDING', attempts = 0, error = NULL, next_attempt_at = now()
                WHERE id = :id AND status = 'FAILED'
                """, Map.of("id", id));
        if (updated == 0) {
            get(id);   // 404, если письма нет
            throw ApiException.conflict("Повторно отправить можно только письмо в статусе FAILED");
        }
        return get(id);
    }

    private RowMapper<NotificationDto.Response> mapper(boolean withBody) {
        return (rs, i) -> new NotificationDto.Response(
                rs.getObject("id", UUID.class), rs.getObject("order_id", UUID.class),
                rs.getString("kind"), rs.getString("recipient"), rs.getString("subject"),
                rs.getString("status"), rs.getInt("attempts"), rs.getString("error"), rs.getString("sent_by"),
                local(rs.getObject("created_at", OffsetDateTime.class)),
                local(rs.getObject("sent_at", OffsetDateTime.class)),
                local(rs.getObject("next_attempt_at", OffsetDateTime.class)),
                withBody ? rs.getString("body") : null);
    }

    private OffsetDateTime local(OffsetDateTime t) {
        return t == null ? null : t.atZoneSameInstant(ZONE).toOffsetDateTime();
    }
}

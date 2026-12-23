package cintie.railway.paymentservice.payment;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import cintie.railway.paymentservice.common.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class PaymentQueryService {

    private static final ZoneId ZONE = ZoneId.of("Europe/Minsk");

    private record Row(UUID id, UUID orderId, BigDecimal amount, String currency, String status,
                       String failureReason, String processedBy, OffsetDateTime createdAt, OffsetDateTime updatedAt) {}

    private final NamedParameterJdbcTemplate jdbc;

    public PageResponse<PaymentDto.Response> list(UUID orderId, PaymentStatus status, int page, int size) {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        MapSqlParameterSource params = new MapSqlParameterSource();
        if (orderId != null) {
            where.append(" AND p.order_id = :orderId");
            params.addValue("orderId", orderId);
        }
        if (status != null) {
            where.append(" AND p.status = :status");
            params.addValue("status", status.name());
        }

        Long total = jdbc.queryForObject("SELECT count(*) FROM payment p" + where, params, Long.class);
        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        params.addValue("limit", safeSize).addValue("offset", (long) safePage * safeSize);

        List<Row> rows = jdbc.query("""
                SELECT p.id, p.order_id, p.amount, p.currency, p.status, p.failure_reason, p.processed_by,
                       p.created_at, p.updated_at
                FROM payment p""" + where + """
                 ORDER BY p.created_at DESC, p.id LIMIT :limit OFFSET :offset
                """, params, (rs, i) -> new Row(
                rs.getObject("id", UUID.class), rs.getObject("order_id", UUID.class),
                rs.getBigDecimal("amount"), rs.getString("currency"), rs.getString("status"),
                rs.getString("failure_reason"), rs.getString("processed_by"),
                rs.getObject("created_at", OffsetDateTime.class), rs.getObject("updated_at", OffsetDateTime.class)));

        // возвраты всех платежей страницы одним запросом
        Map<UUID, List<PaymentDto.RefundView>> refunds = rows.isEmpty() ? Map.of() : jdbc.query("""
                SELECT id, payment_id, amount, currency, reason, created_at
                FROM refund WHERE payment_id IN (:ids) ORDER BY created_at
                """, Map.of("ids", rows.stream().map(Row::id).toList()),
                (rs, i) -> Map.entry(rs.getObject("payment_id", UUID.class),
                        new PaymentDto.RefundView(rs.getObject("id", UUID.class), rs.getBigDecimal("amount"),
                                rs.getString("currency"), rs.getString("reason"),
                                local(rs.getObject("created_at", OffsetDateTime.class)))))
                .stream().collect(Collectors.groupingBy(Map.Entry::getKey,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toList())));

        List<PaymentDto.Response> content = rows.stream().map(r -> {
            List<PaymentDto.RefundView> rf = refunds.getOrDefault(r.id(), List.of());
            BigDecimal refunded = rf.stream().map(PaymentDto.RefundView::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
            return new PaymentDto.Response(r.id(), r.orderId(), r.amount(), r.currency(), r.status(),
                    r.failureReason(), refunded, r.processedBy(), local(r.createdAt()), local(r.updatedAt()), rf);
        }).toList();

        long totalElements = total == null ? 0 : total;
        int totalPages = (int) ((totalElements + safeSize - 1) / safeSize);
        return new PageResponse<>(content, safePage, safeSize, totalElements, totalPages);
    }

    private OffsetDateTime local(OffsetDateTime t) {
        return t == null ? null : t.atZoneSameInstant(ZONE).toOffsetDateTime();
    }
}

package cintie.railway.orderservice.order;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import cintie.railway.orderservice.common.ApiException;
import cintie.railway.orderservice.common.PageResponse;
import cintie.railway.orderservice.config.RailwayProperties;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class OrderQueryService {

    private final OrderRepository orders;
    private final TicketRepository tickets;
    private final OrderStatusHistoryRepository history;
    private final RailwayProperties props;

    public OrderDto.Response get(UUID id) {
        PurchaseOrder o = orders.findById(id).orElseThrow(() -> ApiException.notFound("Заказ", id));
        return toResponse(o, tickets.findByOrderIdOrderByCarriageNumberAscSeatNumberAsc(id),
                history.findByOrderIdOrderByIdAsc(id));
    }

    public PageResponse<OrderDto.Response> list(UUID accountId, Long tripId, OrderStatus status, int page, int size) {
        Specification<PurchaseOrder> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (accountId != null) {
                p.add(cb.equal(root.get("accountId"), accountId));
            }
            if (tripId != null) {
                p.add(cb.equal(root.get("tripId"), tripId));
            }
            if (status != null) {
                p.add(cb.equal(root.get("status"), status));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
        Page<PurchaseOrder> result = orders.findAll(spec, PageRequest.of(Math.max(page, 0),
                Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "createdAt")));

        // билеты всех заказов страницы одним запросом
        Map<UUID, List<Ticket>> byOrder = result.isEmpty() ? Map.of()
                : tickets.findByOrderIdIn(result.getContent().stream().map(PurchaseOrder::getId).toList())
                        .stream().collect(Collectors.groupingBy(Ticket::getOrderId));

        List<OrderDto.Response> content = result.getContent().stream()
                .map(o -> toResponse(o, sorted(byOrder.getOrDefault(o.getId(), List.of())), null))
                .toList();
        return new PageResponse<>(content, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    private List<Ticket> sorted(List<Ticket> list) {
        return list.stream().sorted((a, b) -> a.getCarriageNumber() != b.getCarriageNumber().intValue()
                ? Integer.compare(a.getCarriageNumber(), b.getCarriageNumber())
                : Integer.compare(a.getSeatNumber(), b.getSeatNumber())).toList();
    }

    private OffsetDateTime local(Instant instant) {
        return instant == null ? null : instant.atZone(props.zoneId()).toOffsetDateTime();
    }

    private OrderDto.Response toResponse(PurchaseOrder o, List<Ticket> ts, List<OrderStatusHistory> hs) {
        ZoneId zone = props.zoneId();
        List<OrderDto.TicketView> ticketViews = ts.stream().map(t -> new OrderDto.TicketView(
                t.getId(), t.getTicketNumber(), t.getCarriageNumber(), t.getSeatNumber(), t.getCarriageType(),
                t.getCategory(), t.getPrice(), t.getStatus().name(), local(t.getIssuedAt()), t.getTravelerId(),
                t.fullName(), t.getBirthDate(), t.getPhone(), t.getDocumentType(), t.getDocumentNumber())).toList();
        List<OrderDto.HistoryView> historyViews = hs == null ? null : hs.stream()
                .map(h -> new OrderDto.HistoryView(h.getFromStatus(), h.getToStatus(), h.getReason(),
                        h.getActor(), h.getCreatedAt().atZone(zone).toOffsetDateTime()))
                .toList();
        return new OrderDto.Response(o.getId(), o.getAccountId(), o.getStatus().name(), o.getCancelReason(),
                o.getCreatedBy(), o.getTripId(), o.getTrainNumber(),
                new OrderDto.StationView(o.getFromStationCode(), o.getFromStationName()),
                new OrderDto.StationView(o.getToStationCode(), o.getToStationName()),
                local(o.getDepartureAt()), local(o.getArrivalAt()), o.getContactEmail(),
                o.getTotalAmount(), o.getRefundAmount(), o.getCurrency(),
                local(o.getExpiresAt()), local(o.getCreatedAt()), ticketViews, historyViews);
    }
}

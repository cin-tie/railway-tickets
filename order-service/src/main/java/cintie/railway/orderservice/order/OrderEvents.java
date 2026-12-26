package cintie.railway.orderservice.order;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import cintie.railway.orderservice.config.RailwayProperties;
import cintie.railway.orderservice.events.Events;
import cintie.railway.orderservice.outbox.OutboxService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Формирует события заказа и кладёт их в outbox в текущей транзакции. */
@Component
@RequiredArgsConstructor
public class OrderEvents {

    public record SeatRef(int carriage, int seat) {}

    public record Created(UUID orderId, Long tripId, int fromOrder, int toOrder, int holdMinutes,
                          List<SeatRef> seats) {}

    public record Reserved(UUID orderId, BigDecimal amount, String currency) {}

    public record TicketInfo(String ticketNumber, int carriage, int seat, String carriageType,
                             String passenger, BigDecimal price) {}

    /** Письмо о подтверждении собирается только из этого события: notification не ходит в order-service. */
    public record Confirmed(UUID orderId, UUID accountId, String email, String trainNumber,
                            String fromStation, String toStation, String departureAt,
                            BigDecimal totalAmount, String currency, List<TicketInfo> tickets) {}

    public record Cancelled(UUID orderId, UUID accountId, String email, String reason) {}

    public record RefundRequested(UUID orderId, BigDecimal amount, String currency, String reason) {}

    /** Контракт с notification-service: orderId, accountId, email, amount, currency. */
    public record Refunded(UUID orderId, UUID accountId, String email, BigDecimal amount, String currency) {}

    private final OutboxService outbox;
    private final RailwayProperties props;

    public void created(PurchaseOrder o, List<Ticket> tickets) {
        List<SeatRef> seats = tickets.stream()
                .map(t -> new SeatRef(t.getCarriageNumber(), t.getSeatNumber())).toList();
        outbox.add(Events.ORDER_CREATED, new Created(o.getId(), o.getTripId(), o.getFromOrder(), o.getToOrder(),
                props.holdMinutes(), seats));
    }

    public void reserved(PurchaseOrder o) {
        outbox.add(Events.ORDER_RESERVED, new Reserved(o.getId(), o.getTotalAmount(), o.getCurrency()));
    }

    public void confirmed(PurchaseOrder o, List<Ticket> tickets) {
        List<TicketInfo> infos = tickets.stream()
                .map(t -> new TicketInfo(t.getTicketNumber(), t.getCarriageNumber(), t.getSeatNumber(),
                        t.getCarriageType(), t.fullName(), t.getPrice()))
                .toList();
        outbox.add(Events.ORDER_CONFIRMED, new Confirmed(o.getId(), o.getAccountId(), o.getContactEmail(),
                o.getTrainNumber(), o.getFromStationName(), o.getToStationName(), o.getDepartureAt().toString(),
                o.getTotalAmount(), o.getCurrency(), infos));
    }

    public void cancelled(PurchaseOrder o) {
        outbox.add(Events.ORDER_CANCELLED,
                new Cancelled(o.getId(), o.getAccountId(), o.getContactEmail(), o.getCancelReason()));
    }

    /** Возврат на полную сумму заказа (компенсация сагой). */
    public void refundRequested(PurchaseOrder o, String reason) {
        refundRequested(o, o.getTotalAmount(), reason);
    }

    public void refundRequested(PurchaseOrder o, BigDecimal amount, String reason) {
        outbox.add(Events.ORDER_REFUND_REQUESTED, new RefundRequested(o.getId(), amount, o.getCurrency(), reason));
    }

    public void refunded(PurchaseOrder o, BigDecimal amount) {
        outbox.add(Events.ORDER_REFUNDED,
                new Refunded(o.getId(), o.getAccountId(), o.getContactEmail(), amount, o.getCurrency()));
    }
}

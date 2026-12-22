package cintie.railway.inventoryservice.events;

import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Формат событий order-service (контракт). Описаны только нужные нам поля. */
public final class OrderMessages {
    private OrderMessages() {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Seat(int carriage, int seat) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Created(UUID orderId, Long tripId, Integer fromOrder, Integer toOrder,
                          Integer holdMinutes, List<Seat> seats) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CreatedEvent(String messageId, Created payload) {}

    /** Для order.confirmed, order.cancelled, order.refunded нужен только номер заказа. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record OrderRef(UUID orderId) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RefEvent(String messageId, OrderRef payload) {}
}

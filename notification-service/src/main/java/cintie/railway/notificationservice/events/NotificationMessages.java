package cintie.railway.notificationservice.events;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Форматы входящих событий order-service (контракт). Лишние поля игнорируются. */
public final class NotificationMessages {
    private NotificationMessages() {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TicketInfo(String ticketNumber, Integer carriage, Integer seat, String carriageType,
                             String passenger, BigDecimal price) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Confirmed(UUID orderId, UUID accountId, String email, String trainNumber,
                            String fromStation, String toStation, String departureAt,
                            BigDecimal totalAmount, String currency, List<TicketInfo> tickets) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ConfirmedEvent(String messageId, Confirmed payload) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Cancelled(UUID orderId, UUID accountId, String email, String reason) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CancelledEvent(String messageId, Cancelled payload) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Refunded(UUID orderId, UUID accountId, String email, BigDecimal amount, String currency) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RefundedEvent(String messageId, Refunded payload) {}
}

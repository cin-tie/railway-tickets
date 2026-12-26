package cintie.railway.orderservice.saga;

import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Форматы входящих событий (контракт). Лишние поля игнорируются. */
public final class SagaMessages {
    private SagaMessages() {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Reserved(UUID orderId, String expiresAt) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ReservedEvent(String messageId, Reserved payload) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Rejected(UUID orderId, String reason) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RejectedEvent(String messageId, Rejected payload) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Expired(UUID orderId) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ExpiredEvent(String messageId, Expired payload) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Completed(UUID orderId) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CompletedEvent(String messageId, Completed payload) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Failed(UUID orderId, String reason) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record FailedEvent(String messageId, Failed payload) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Refunded(UUID orderId, java.math.BigDecimal amount) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RefundedEvent(String messageId, Refunded payload) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TripCancelled(Long tripId) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TripCancelledEvent(String messageId, TripCancelled payload) {}
}

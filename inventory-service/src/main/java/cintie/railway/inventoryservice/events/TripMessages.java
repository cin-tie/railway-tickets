package cintie.railway.inventoryservice.events;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Формат сообщений каталога (контракт). Лишние поля игнорируются, чтобы каталог мог добавлять свои. */
public final class TripMessages {
    private TripMessages() {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Carriage(int carriageNumber, String carriageType, int seatsCount) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ScheduledPayload(Long tripId, String departureAt, int stopsCount, List<Carriage> carriages) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ScheduledEvent(String messageId, ScheduledPayload payload) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CancelledPayload(Long tripId) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CancelledEvent(String messageId, CancelledPayload payload) {}
}

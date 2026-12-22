package cintie.railway.inventoryservice.seat;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class SeatDto {
    private SeatDto() {}

    public record CarriageSeats(int carriageNumber, String carriageType, int seatsCount,
                                int freeCount, List<Integer> occupied) {}

    /** Занятые места указаны на участке [fromOrder; toOrder): любая бронь, пересекающаяся с ним. */
    public record SeatMap(long tripId, String status, int fromOrder, int toOrder, OffsetDateTime departureAt,
                          int totalSeats, int freeSeats, List<CarriageSeats> carriages) {}

    public record TypeAvailability(String carriageType, int total, int free) {}

    public record Availability(long tripId, String status, int fromOrder, int toOrder,
                               int totalSeats, int freeSeats, List<TypeAvailability> byType) {}

    public record BatchItem(@NotNull Long tripId, @NotNull @Min(1) Integer from, @NotNull @Min(2) Integer to) {}

    public record BatchRequest(
            @NotEmpty @Size(max = 50, message = "не больше 50 рейсов за запрос") List<@Valid BatchItem> items) {}

    public record ReservationView(UUID id, long tripId, int carriageNumber, int seatNumber,
                                  int fromOrder, int toOrder, String status, String releaseReason,
                                  OffsetDateTime expiresAt) {}
}

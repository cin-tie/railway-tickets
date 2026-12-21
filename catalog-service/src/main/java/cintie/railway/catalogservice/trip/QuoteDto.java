package cintie.railway.catalogservice.trip;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import cintie.railway.catalogservice.common.StationRef;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

public final class QuoteDto {
    private QuoteDto() {}

    public record Item(
            @NotNull @Min(1) Integer carriageNumber,
            @NotNull @Min(1) Integer seatNumber,
            @NotNull @PastOrPresent LocalDate birthDate) {}

    public record Request(
            @NotBlank String fromStation,
            @NotBlank String toStation,
            @NotEmpty @Size(max = 20) List<@Valid Item> tickets) {}

    public record TicketLine(int carriageNumber, int seatNumber, String carriageType,
                             String category, BigDecimal price) {}

    public record Response(Long tripId, String routeCode, String trainNumber,
                           StationRef from, StationRef to, int fromOrder, int toOrder,
                           OffsetDateTime departureAt, OffsetDateTime arrivalAt, int distanceKm,
                           String currency, List<TicketLine> tickets, BigDecimal total) {}
}

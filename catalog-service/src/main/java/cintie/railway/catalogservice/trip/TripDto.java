package cintie.railway.catalogservice.trip;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import cintie.railway.catalogservice.common.StationRef;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public final class TripDto {
    private TripDto() {}

    /** departureAt: местное время первой станции маршрута, без смещения: 2026-12-25T06:00:00. */
    public record CreateRequest(@NotNull Long routeId, @NotNull LocalDateTime departureAt) {}

    public record GenerateRequest(
            @NotNull LocalDate fromDate,
            @NotNull LocalDate toDate,
            @NotEmpty Set<DayOfWeek> daysOfWeek,
            @NotNull LocalTime departureTime) {}

    public record GenerateResponse(int created, int skippedExisting, int skippedPast) {}

    public record Summary(Long id, Long routeId, String routeCode, String routeName, String trainNumber,
                          TripStatus status, StationRef from, StationRef to,
                          OffsetDateTime departureAt, OffsetDateTime arrivalAt) {}

    public record StopView(int stopOrder, StationRef station, OffsetDateTime arrivalAt,
                           OffsetDateTime departureAt, int distanceKm) {}

    public record CarriageView(int carriageNumber, String carriageTypeCode, String carriageTypeName, int seatsCount) {}

    public record Detail(Summary trip, List<StopView> stops, List<CarriageView> carriages) {}

    /** Строка выдачи поиска: рейс на выбранном участке и цены взрослого билета по типам вагонов. */
    public record SearchResult(Long tripId, String routeCode, String trainNumber, String trainName,
                               StationRef from, StationRef to, int fromOrder, int toOrder,
                               OffsetDateTime departureAt, OffsetDateTime arrivalAt, int distanceKm,
                               Map<String, BigDecimal> prices) {}
}

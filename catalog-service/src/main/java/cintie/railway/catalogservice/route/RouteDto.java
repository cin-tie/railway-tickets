package cintie.railway.catalogservice.route;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class RouteDto {
    private RouteDto() {}

    public record Request(
            @NotBlank @Pattern(regexp = "[A-Z0-9-]{3,20}",
                    message = "код: 3–20 символов, заглавные латинские буквы, цифры и дефис") String code,
            @NotBlank @Size(max = 150) String name,
            @NotNull Long trainId,
            Boolean active) {}

    /** Остановка в запросе. Номер остановки не передаётся: он равен позиции в списке. */
    public record StopItem(
            @NotBlank String stationCode,
            @Min(0) Integer arrivalOffsetMin,
            @Min(0) Integer departureOffsetMin,
            @NotNull @Min(0) Integer distanceKm) {}

    public record StopsRequest(
            @NotNull @Size(min = 2, max = 50, message = "в маршруте должно быть от 2 до 50 остановок")
            List<@Valid StopItem> stops) {}

    public record StopView(Integer stopOrder, String stationCode, String stationName,
                           Integer arrivalOffsetMin, Integer departureOffsetMin, Integer distanceKm) {}

    public record Response(Long id, String code, String name, Long trainId, String trainNumber,
                           boolean active, List<StopView> stops) {
        public static Response of(Route r, List<RouteStop> stops) {
            return new Response(r.getId(), r.getCode(), r.getName(),
                    r.getTrain().getId(), r.getTrain().getNumber(), r.isActive(),
                    stops.stream().map(s -> new StopView(s.getStopOrder(), s.getStation().getCode(),
                            s.getStation().getName(), s.getArrivalOffsetMin(),
                            s.getDepartureOffsetMin(), s.getDistanceKm())).toList());
        }
    }
}

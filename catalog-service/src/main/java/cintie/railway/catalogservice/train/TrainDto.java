package cintie.railway.catalogservice.train;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class TrainDto {
    private TrainDto() {}

    public record Request(
            @NotBlank @Size(max = 10) String number,
            @Size(max = 100) String name,
            @NotNull TrainKind kind,
            Boolean active) {}

    public record CarriageItem(
            @NotNull @Min(1) @Max(99) Integer carriageNumber,
            @NotBlank String carriageTypeCode) {}

    public record CarriagesRequest(
            @NotEmpty(message = "в составе должен быть минимум один вагон")
            @Size(max = 30, message = "в составе не больше 30 вагонов")
            List<@Valid CarriageItem> carriages) {}

    public record CarriageView(Integer carriageNumber, String carriageTypeCode,
                               String carriageTypeName, Integer seatsCount) {}

    public record Response(Long id, String number, String name, TrainKind kind, boolean active,
                           int totalSeats, List<CarriageView> carriages) {
        public static Response of(Train t, List<TrainCarriage> cs) {
            List<CarriageView> views = cs.stream()
                    .map(c -> new CarriageView(c.getCarriageNumber(), c.getCarriageType().getCode(),
                            c.getCarriageType().getName(), c.getCarriageType().getSeatsCount()))
                    .toList();
            int total = views.stream().mapToInt(CarriageView::seatsCount).sum();
            return new Response(t.getId(), t.getNumber(), t.getName(), t.getKind(), t.isActive(), total, views);
        }
    }
}

package cintie.railway.catalogservice.fare;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public final class FareDto {
    private FareDto() {}

    public record Request(
            @NotNull Long routeId,
            @NotBlank String carriageTypeCode,
            @NotNull @DecimalMin("0.0001") @Digits(integer = 4, fraction = 4) BigDecimal pricePerKm,
            @NotNull LocalDate validFrom,
            LocalDate validTo) {}

    public record Response(Long id, Long routeId, String routeCode, String carriageTypeCode,
                           BigDecimal pricePerKm, LocalDate validFrom, LocalDate validTo) {
        public static Response from(Fare f) {
            return new Response(f.getId(), f.getRoute().getId(), f.getRoute().getCode(),
                    f.getCarriageType().getCode(), f.getPricePerKm(), f.getValidFrom(), f.getValidTo());
        }
    }
}

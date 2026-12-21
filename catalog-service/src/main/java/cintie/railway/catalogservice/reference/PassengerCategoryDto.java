package cintie.railway.catalogservice.reference;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class PassengerCategoryDto {
    private PassengerCategoryDto() {}

    public record Request(
            @NotBlank @Pattern(regexp = "[A-Z_]{2,20}",
                    message = "код: 2–20 символов, заглавные латинские буквы и _") String code,
            @NotBlank @Size(max = 50) String name,
            @NotNull @DecimalMin("0.00") @DecimalMax("1.00") BigDecimal coefficient,
            @Min(0) @Max(120) Integer maxAge) {}

    public record Response(String code, String name, BigDecimal coefficient, Integer maxAge) {
        public static Response from(PassengerCategory c) {
            return new Response(c.getCode(), c.getName(), c.getCoefficient(), c.getMaxAge());
        }
    }
}

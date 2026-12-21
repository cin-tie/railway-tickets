package cintie.railway.catalogservice.reference;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class CarriageTypeDto {
    private CarriageTypeDto() {}

    public record Request(
            @NotBlank @Pattern(regexp = "[A-Z_]{2,20}",
                    message = "код: 2–20 символов, заглавные латинские буквы и _") String code,
            @NotBlank @Size(max = 50) String name,
            @NotNull @Min(1) @Max(200) Integer seatsCount) {}

    public record Response(Long id, String code, String name, Integer seatsCount) {
        public static Response from(CarriageType t) {
            return new Response(t.getId(), t.getCode(), t.getName(), t.getSeatsCount());
        }
    }
}

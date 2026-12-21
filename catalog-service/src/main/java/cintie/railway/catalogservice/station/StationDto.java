package cintie.railway.catalogservice.station;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class StationDto {
    private StationDto() {}

    public record Request(
            @NotBlank @Pattern(regexp = "[A-Z0-9]{2,10}",
                    message = "код: 2–10 символов, заглавные латинские буквы и цифры") String code,
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Size(max = 100) String city,
            @Size(max = 50) String timezone) {}

    public record Response(Long id, String code, String name, String city, String timezone) {
        public static Response from(Station s) {
            return new Response(s.getId(), s.getCode(), s.getName(), s.getCity(), s.getTimezone());
        }
    }
}

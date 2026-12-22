package cintie.railway.passengerservice.account;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import cintie.railway.passengerservice.traveler.Traveler;
import cintie.railway.passengerservice.traveler.TravelerDto;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class AccountDto {
    private AccountDto() {}

    public record CreateRequest(@NotBlank(message = "обязательное поле") @Email @Size(max = 200) String email) {}

    public record ActiveRequest(@NotNull(message = "обязательное поле") Boolean active) {}

    public record ResolveRequest(
            @NotNull(message = "обязательное поле") UUID accountId,
            @NotEmpty(message = "укажите хотя бы одного пассажира")
            @Size(max = 20, message = "не больше 20 пассажиров за запрос") List<@NotNull UUID> travelerIds) {}

    public record ResolveResponse(UUID accountId, String email, List<TravelerDto.Response> travelers) {}

    /** hasLogin: false значит, что учётную запись завёл администратор и человек ещё не регистрировался. */
    public record Response(UUID id, String email, boolean hasLogin, boolean active, Instant createdAt,
                           List<TravelerDto.Response> travelers) {
        public static Response of(Account a, List<Traveler> travelers) {
            return new Response(a.getId(), a.getEmail(), a.getKeycloakId() != null, a.isActive(),
                    a.getCreatedAt(), travelers.stream().map(TravelerDto.Response::from).toList());
        }
    }
}

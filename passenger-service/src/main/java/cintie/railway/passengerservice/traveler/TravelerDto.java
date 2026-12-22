package cintie.railway.passengerservice.traveler;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

public final class TravelerDto {
    private TravelerDto() {}

    static final String REQUIRED = "обязательное поле";
    static final String NAME_REGEX = "[\\p{L}][\\p{L} '\\-]*";
    static final String NAME_MESSAGE = "только буквы, пробел, дефис и апостроф";

    /** Все поля обязательны: без них билет оформить нельзя. */
    public record Request(
            @NotBlank(message = REQUIRED) @Size(max = 80)
            @Pattern(regexp = NAME_REGEX, message = NAME_MESSAGE) String lastName,
            @NotBlank(message = REQUIRED) @Size(max = 80)
            @Pattern(regexp = NAME_REGEX, message = NAME_MESSAGE) String firstName,
            @NotBlank(message = REQUIRED) @Size(max = 80)
            @Pattern(regexp = NAME_REGEX, message = NAME_MESSAGE) String middleName,
            @NotNull(message = REQUIRED)
            @PastOrPresent(message = "дата рождения не может быть в будущем") LocalDate birthDate,
            @NotBlank(message = REQUIRED) @Size(max = 30) String phone,
            @NotNull(message = REQUIRED) DocumentType documentType,
            @NotBlank(message = REQUIRED) @Size(max = 30) String documentNumber) {}

    public record Response(UUID id, UUID accountId, boolean self,
                           String lastName, String firstName, String middleName, String fullName,
                           LocalDate birthDate, String phone,
                           DocumentType documentType, String documentNumber) {
        public static Response from(Traveler t) {
            return new Response(t.getId(), t.getAccountId(), t.isSelf(),
                    t.getLastName(), t.getFirstName(), t.getMiddleName(),
                    t.getLastName() + " " + t.getFirstName() + " " + t.getMiddleName(),
                    t.getBirthDate(), t.getPhone(), t.getDocumentType(), t.getDocumentNumber());
        }
    }
}

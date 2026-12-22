package cintie.railway.passengerservice.traveler;

import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.util.Locale;
import java.util.regex.Pattern;

import cintie.railway.passengerservice.common.ApiException;
import org.springframework.stereotype.Component;

/**
 * Приводит данные пассажира к единому виду и проверяет то, что не выразить аннотациями.
 * Единый вид важен: по нормализованному номеру документа ищут и отсекают дубли.
 */
@Component
public class TravelerValidator {

    /** Нормализованные данные, готовые к записи. */
    public record Data(String lastName, String firstName, String middleName, LocalDate birthDate,
                       String phone, DocumentType documentType, String documentNumber) {}

    private static final ZoneId ZONE = ZoneId.of("Europe/Minsk");
    private static final LocalDate MIN_BIRTH = LocalDate.of(1900, 1, 1);
    private static final int PASSPORT_AGE = 14;

    private static final Pattern PHONE = Pattern.compile("^\\+375\\d{9}$");
    private static final Pattern RB_DOCUMENT = Pattern.compile("^[A-Z]{2}\\d{7}$");
    private static final Pattern FOREIGN_PASSPORT = Pattern.compile("^[A-Z0-9]{6,12}$");
    private static final Pattern BIRTH_CERTIFICATE = Pattern.compile("^[\\p{L}\\p{N} \\-]{5,30}$");

    // Кириллические буквы, неотличимые от латинских: пользователь легко вводит «МР» вместо «MP»
    private static final String CYRILLIC = "АВЕКМНОРСТХ";
    private static final String LATIN = "ABEKMHOPCTX";

    public Data normalize(TravelerDto.Request r) {
        if (r.birthDate().isBefore(MIN_BIRTH)) {
            throw ApiException.badRequest("birthDate", "дата рождения не может быть раньше 1900 года");
        }
        String phone = phone(r.phone());
        String document = document(r.documentType(), r.documentNumber());
        checkAge(r.documentType(), r.birthDate());
        return new Data(clean(r.lastName()), clean(r.firstName()), clean(r.middleName()),
                r.birthDate(), phone, r.documentType(), document);
    }

    private String clean(String s) {
        return s.trim().replaceAll("\\s+", " ");
    }

    /** +375 (29) 123-45-67, 375291234567 и 80291234567 превращаются в +375291234567. */
    private String phone(String raw) {
        String p = raw.replaceAll("[\\s()\\-]", "");
        if (p.startsWith("375")) {
            p = "+" + p;
        } else if (p.startsWith("80") && p.length() == 11) {
            p = "+375" + p.substring(2);
        }
        if (!PHONE.matcher(p).matches()) {
            throw ApiException.badRequest("phone", "формат: +375XXXXXXXXX, например +375291234567");
        }
        return p;
    }

    private String document(DocumentType type, String raw) {
        String d = raw.trim().toUpperCase(Locale.ROOT).replaceAll("\\s+", " ");
        Pattern pattern;
        String message;
        if (type == DocumentType.BIRTH_CERTIFICATE) {
            pattern = BIRTH_CERTIFICATE;
            message = "свидетельство о рождении: серия и номер, 5–30 символов (буквы, цифры, пробел, дефис)";
        } else {
            d = latinize(d.replace(" ", "").replace("-", ""));
            if (type == DocumentType.FOREIGN_PASSPORT) {
                pattern = FOREIGN_PASSPORT;
                message = "заграничный паспорт: 6–12 латинских букв и цифр";
            } else {
                pattern = RB_DOCUMENT;
                message = "формат: 2 латинские буквы и 7 цифр, например MP1234567";
            }
        }
        if (!pattern.matcher(d).matches()) {
            throw ApiException.badRequest("documentNumber", message);
        }
        return d;
    }

    private String latinize(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (char c : s.toCharArray()) {
            int i = CYRILLIC.indexOf(c);
            sb.append(i >= 0 ? LATIN.charAt(i) : c);
        }
        return sb.toString();
    }

    /** Бизнес-правило (учебное): паспорт и ID-карта с 14 лет, до этого свидетельство о рождении. */
    private void checkAge(DocumentType type, LocalDate birthDate) {
        int age = Period.between(birthDate, LocalDate.now(ZONE)).getYears();
        boolean passport = type == DocumentType.PASSPORT_RB || type == DocumentType.ID_CARD_RB;
        if (passport && age < PASSPORT_AGE) {
            throw ApiException.unprocessable("Паспорт и ID-карта выдаются с " + PASSPORT_AGE
                    + " лет: для этого пассажира выберите свидетельство о рождении");
        }
        if (type == DocumentType.BIRTH_CERTIFICATE && age >= PASSPORT_AGE) {
            throw ApiException.unprocessable("Свидетельство о рождении подходит только до " + PASSPORT_AGE
                    + " лет: выберите паспорт или ID-карту");
        }
    }
}

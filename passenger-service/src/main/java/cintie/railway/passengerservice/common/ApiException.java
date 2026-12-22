package cintie.railway.passengerservice.common;

import java.util.Map;

import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final Map<String, String> errors;

    private ApiException(HttpStatus status, String message, Map<String, String> errors) {
        super(message);
        this.status = status;
        this.errors = errors;
    }

    public HttpStatus getStatus() {
        return status;
    }

    /** Ошибки по полям (формат как у ошибок валидации). Для остальных ошибок пусто. */
    public Map<String, String> getErrors() {
        return errors;
    }

    public static ApiException notFound(String what, Object id) {
        return new ApiException(HttpStatus.NOT_FOUND, "Не найдено: " + what + " (" + id + ")", Map.of());
    }

    /** 400 с указанием поля: клиент (форма в админке) подсветит именно его. */
    public static ApiException badRequest(String field, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "Ошибка валидации запроса", Map.of(field, message));
    }

    public static ApiException forbidden(String message) {
        return new ApiException(HttpStatus.FORBIDDEN, message, Map.of());
    }

    public static ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, message, Map.of());
    }

    public static ApiException unprocessable(String message) {
        return new ApiException(HttpStatus.valueOf(422), message, Map.of());
    }
}

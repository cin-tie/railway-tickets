package cintie.railway.orderservice.client;

import java.util.Map;

import cintie.railway.orderservice.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;

/** Превращает 4xx смежного сервиса в нашу бизнес-ошибку с тем же текстом. */
final class Upstream {
    private Upstream() {}

    static ApiException translate(String service, HttpClientErrorException e) {
        int code = e.getStatusCode().value();
        String detail = "Сервис " + service + " ответил " + code;
        try {
            Map<?, ?> body = e.getResponseBodyAs(Map.class);
            if (body != null && body.get("detail") != null) {
                detail = body.get("detail").toString();
            }
        } catch (RuntimeException ignored) {
            // тело не разобралось: оставляем общий текст
        }
        HttpStatus status = switch (code) {
            case 403 -> HttpStatus.FORBIDDEN;
            case 404 -> HttpStatus.NOT_FOUND;
            case 409 -> HttpStatus.CONFLICT;
            case 401 -> HttpStatus.BAD_GATEWAY;   // наш токен отвергнут: это не ошибка клиента
            default -> HttpStatus.valueOf(422);
        };
        return ApiException.of(status, detail);
    }
}

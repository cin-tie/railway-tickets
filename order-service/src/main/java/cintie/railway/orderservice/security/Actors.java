package cintie.railway.orderservice.security;

import org.springframework.security.oauth2.jwt.Jwt;

/** Имя того, кто выполнил действие. Попадает в историю заказа. */
public final class Actors {
    private Actors() {}

    public static String of(Jwt jwt) {
        String name = jwt.getClaimAsString("preferred_username");
        return name != null && !name.isBlank() ? name : jwt.getSubject();
    }
}

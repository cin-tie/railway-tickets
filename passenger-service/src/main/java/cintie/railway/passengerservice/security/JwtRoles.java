package cintie.railway.passengerservice.security;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.springframework.security.oauth2.jwt.Jwt;

/** Роли Keycloak из токена. Используется и в SecurityConfig, и в бизнес-проверках владельца. */
public final class JwtRoles {
    private JwtRoles() {}

    public static List<String> realmRoles(Jwt jwt) {
        Map<String, Object> access = jwt.getClaim("realm_access");
        if (access == null) {
            return List.of();
        }
        Object roles = access.get("roles");
        if (!(roles instanceof Collection<?> list)) {
            return List.of();
        }
        return list.stream().map(Object::toString).toList();
    }

    public static boolean isAdmin(Jwt jwt) {
        return realmRoles(jwt).contains("ADMIN");
    }
}

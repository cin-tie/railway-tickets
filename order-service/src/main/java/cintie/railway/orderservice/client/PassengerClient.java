package cintie.railway.orderservice.client;

import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

@Component
public class PassengerClient {

    /** Даты оставлены строками: так формат не зависит от настроек JSON клиента. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Traveler(UUID id, String lastName, String firstName, String middleName,
                           String birthDate, String phone, String documentType, String documentNumber) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Resolved(UUID accountId, String email, List<Traveler> travelers) {}

    public record ResolveRequest(UUID accountId, List<UUID> travelerIds) {}

    private final RestClient client;

    public PassengerClient(RestClient.Builder builder) {
        this.client = builder.clone().baseUrl("http://passenger-service").build();
    }

    /** Данные выбранных пассажиров. Сервис проверяет, что все они принадлежат этой учётной записи. */
    public Resolved resolve(String token, UUID accountId, List<UUID> travelerIds) {
        try {
            return client.post().uri("/travelers/resolve")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new ResolveRequest(accountId, travelerIds))
                    .retrieve()
                    .body(Resolved.class);
        } catch (HttpClientErrorException e) {
            throw Upstream.translate("passenger-service", e);
        }
    }
}

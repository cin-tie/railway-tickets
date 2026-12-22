package cintie.railway.orderservice.client;

import java.math.BigDecimal;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

@Component
public class CatalogClient {

    public record Item(int carriageNumber, int seatNumber, String birthDate) {}

    public record QuoteRequest(String fromStation, String toStation, List<Item> tickets) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Station(String code, String name) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Line(int carriageNumber, int seatNumber, String carriageType, String category, BigDecimal price) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Quote(Long tripId, String trainNumber, Station from, Station to, int fromOrder, int toOrder,
                        String departureAt, String arrivalAt, String currency,
                        List<Line> tickets, BigDecimal total) {}

    private final RestClient client;

    public CatalogClient(RestClient.Builder builder) {
        this.client = builder.clone().baseUrl("http://catalog-service").build();
    }

    /** Цены, категории, снимок рейса и проверка окна продаж, вагонов и мест. */
    public Quote quote(String token, long tripId, QuoteRequest request) {
        try {
            return client.post().uri("/trips/{id}/quote", tripId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(Quote.class);
        } catch (HttpClientErrorException e) {
            throw Upstream.translate("catalog-service", e);
        }
    }
}

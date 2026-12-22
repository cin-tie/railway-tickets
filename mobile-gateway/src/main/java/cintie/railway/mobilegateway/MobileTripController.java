package cintie.railway.mobilegateway;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/mobile")
public class MobileTripController {

    // ответ catalog-service (берём только нужные поля)
    record Station(String code, String name) {}

    record CatalogResult(Long tripId, String trainNumber, Station from, Station to, int fromOrder, int toOrder,
                         String departureAt, String arrivalAt, Map<String, BigDecimal> prices) {}

    // запрос и ответ inventory-service
    record BatchItem(Long tripId, int from, int to) {}

    record BatchRequest(List<BatchItem> items) {}

    record TypeAvailability(String carriageType, int total, int free) {}

    record Availability(Long tripId, String status, int totalSeats, int freeSeats, List<TypeAvailability> byType) {}

    // то, что получает мобильное приложение
    record TripCard(Long tripId, String trainNumber, Station from, Station to,
                    String departureAt, String arrivalAt, Map<String, BigDecimal> prices,
                    Integer freeSeats, Map<String, Integer> freeByType) {}

    private final WebClient catalog;
    private final WebClient inventory;

    public MobileTripController(WebClient.Builder builder) {
        this.catalog = builder.clone().baseUrl("http://catalog-service").build();
        this.inventory = builder.clone().baseUrl("http://inventory-service").build();
    }

    /**
     * Поиск рейсов с ценами и свободными местами одним запросом.
     * Если inventory недоступен, выдача всё равно приходит, просто без поля freeSeats (деградация, а не ошибка).
     */
    @GetMapping("/trips/search")
    public Mono<List<TripCard>> search(@RequestParam String from, @RequestParam String to,
                                       @RequestParam String date,
                                       @RequestHeader(HttpHeaders.AUTHORIZATION) String auth) {
        return catalog.get()
                .uri(u -> u.path("/trips/search")
                        .queryParam("from", from).queryParam("to", to).queryParam("date", date).build())
                .header(HttpHeaders.AUTHORIZATION, auth)
                .retrieve()
                .bodyToFlux(CatalogResult.class)
                .collectList()
                .flatMap(found -> {
                    if (found.isEmpty()) {
                        return Mono.just(List.<TripCard>of());
                    }
                    BatchRequest req = new BatchRequest(found.stream()
                            .map(r -> new BatchItem(r.tripId(), r.fromOrder(), r.toOrder())).toList());
                    return inventory.post().uri("/availability/batch")
                            .header(HttpHeaders.AUTHORIZATION, auth)
                            .bodyValue(req)
                            .retrieve()
                            .bodyToFlux(Availability.class)
                            .collectMap(Availability::tripId)
                            .timeout(Duration.ofSeconds(2))
                            .onErrorReturn(Map.<Long, Availability>of())
                            .map(free -> found.stream().map(r -> card(r, free.get(r.tripId()))).toList());
                })
                .timeout(Duration.ofSeconds(6));
    }

    private TripCard card(CatalogResult r, Availability a) {
        Map<String, Integer> byType = a == null ? null : a.byType().stream().collect(Collectors.toMap(
                TypeAvailability::carriageType, TypeAvailability::free, (x, y) -> x, LinkedHashMap::new));
        return new TripCard(r.tripId(), r.trainNumber(), r.from(), r.to(), r.departureAt(), r.arrivalAt(),
                r.prices(), a == null ? null : a.freeSeats(), byType);
    }

    /** Ошибки сервисов (400, 422 и т. д.) возвращаем клиенту как есть, а не превращаем в 500. */
    @ExceptionHandler(WebClientResponseException.class)
    public ResponseEntity<String> upstreamError(WebClientResponseException e) {
        MediaType type = e.getHeaders().getContentType() != null
                ? e.getHeaders().getContentType() : MediaType.APPLICATION_JSON;
        return ResponseEntity.status(e.getStatusCode()).contentType(type).body(e.getResponseBodyAsString());
    }
}

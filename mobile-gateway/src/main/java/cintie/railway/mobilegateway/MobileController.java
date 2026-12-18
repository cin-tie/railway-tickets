package cintie.railway.mobilegateway;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/mobile")
public class MobileController {

  record StationFull(Long id, String code, String name, String city) {
  }

  record StationShort(Long id, String code, String name) {
  }

  record Dashboard(long stationsCount, Instant generatedAt) {
  }

  private final WebClient catalog;

  public MobileController(WebClient.Builder builder) {
    this.catalog = builder.baseUrl("http://catalog-service").build();
  }

  /** Компактный список станций: на два поля меньше, чем в полном ответе. */
  @GetMapping("/stations")
  public Mono<List<StationShort>> stations(
      @RequestHeader(HttpHeaders.AUTHORIZATION) String auth) {
    return catalog.get().uri("/stations")
        .header(HttpHeaders.AUTHORIZATION, auth)
        .retrieve()
        .bodyToFlux(StationFull.class)
        .map(s -> new StationShort(s.id(), s.code(), s.name()))
        .collectList()
        .timeout(Duration.ofSeconds(5));
  }

  /**
   * Один запрос на главный экран. Сейчас источник один (каталог),
   * позже сюда добавятся заказы и статистика через Mono.zip.
   */
  @GetMapping("/dashboard")
  public Mono<Dashboard> dashboard(
      @RequestHeader(HttpHeaders.AUTHORIZATION) String auth) {
    Mono<Long> stationsCount = catalog.get().uri("/stations")
        .header(HttpHeaders.AUTHORIZATION, auth)
        .retrieve()
        .bodyToFlux(StationFull.class)
        .count();

    // позже: Mono.zip(stationsCount, ordersStats, ...).map(t -> new Dashboard(...))
    return stationsCount
        .map(count -> new Dashboard(count, Instant.now()))
        .timeout(Duration.ofSeconds(5));
  }
}

package cintie.railway.orderservice.config;

import java.time.Duration;

import cintie.railway.orderservice.common.ApiException;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JCircuitBreakerFactory;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JConfigBuilder;
import org.springframework.cloud.client.circuitbreaker.Customizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ResilienceConfig {

    /**
     * Размыкатель цепи для вызовов смежных сервисов.
     * Окно из 10 вызовов: если минимум 5 вызовов и больше половины упали, цепь размыкается на 10 секунд,
     * и клиент сразу получает 503 вместо ожидания таймаута.
     * Бизнес-ошибки (ApiException: 404, 422 ...) не считаются отказом сервиса и цепь не размыкают.
     * По умолчанию лимит времени 1 секунда, для нас мало, поэтому 5 секунд.
     */
    @Bean
    public Customizer<Resilience4JCircuitBreakerFactory> circuitBreakerCustomizer() {
        return factory -> factory.configureDefault(id -> new Resilience4JConfigBuilder(id)
                .circuitBreakerConfig(CircuitBreakerConfig.custom()
                        .slidingWindowSize(10)
                        .minimumNumberOfCalls(5)
                        .failureRateThreshold(50)
                        .waitDurationInOpenState(Duration.ofSeconds(10))
                        .ignoreExceptions(ApiException.class)
                        .build())
                .timeLimiterConfig(TimeLimiterConfig.custom()
                        .timeoutDuration(Duration.ofSeconds(5))
                        .build())
                .build());
    }
}

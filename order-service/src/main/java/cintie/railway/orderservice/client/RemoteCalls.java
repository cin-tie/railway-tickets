package cintie.railway.orderservice.client;

import java.util.function.Supplier;

import cintie.railway.orderservice.common.ApiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Component;

/** Единая обёртка для синхронных вызовов: размыкатель цепи, таймаут, понятная ошибка 503. */
@Slf4j
@Component
@RequiredArgsConstructor
public class RemoteCalls {

    private final CircuitBreakerFactory<?, ?> factory;

    public <T> T call(String service, Supplier<T> supplier) {
        return factory.create(service).run(supplier, ex -> {
            for (Throwable t = ex; t != null; t = t.getCause()) {
                if (t instanceof ApiException api) {
                    throw api;   // бизнес-ошибка смежного сервиса: отдаём клиенту как есть
                }
            }
            log.warn("Вызов {} не удался: {}", service, ex.toString());
            throw ApiException.unavailable(service);
        });
    }
}

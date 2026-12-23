package cintie.railway.paymentservice.gateway;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Эмулятор внешнего платёжного шлюза. Данные карты не принимает: достаточно суммы и валюты. */
@Component
@RequiredArgsConstructor
public class PaymentGateway {

    public record Result(boolean approved, String failureReason) {}

    private static final List<String> REASONS = List.of("INSUFFICIENT_FUNDS", "CARD_DECLINED", "BANK_UNAVAILABLE");

    private final EmulatorSettings settings;

    public Result charge(BigDecimal amount, String currency) {
        pause();
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        if (rnd.nextDouble() < settings.failureRate()) {
            return new Result(false, REASONS.get(rnd.nextInt(REASONS.size())));
        }
        return new Result(true, null);
    }

    /** Возврат денег в эмуляторе всегда успешен, но тоже не мгновенен. */
    public void refund(BigDecimal amount, String currency) {
        pause();
    }

    private void pause() {
        int min = settings.delayMinMs();
        int max = Math.max(min, settings.delayMaxMs());
        long ms = min == max ? min : ThreadLocalRandom.current().nextLong(min, max + 1L);
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Обработка платежа прервана", e);
        }
    }
}

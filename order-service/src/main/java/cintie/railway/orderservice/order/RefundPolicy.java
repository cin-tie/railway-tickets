package cintie.railway.orderservice.order;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;

import cintie.railway.orderservice.config.RailwayProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Единственное место, где считается сумма возврата: процент от суммы заказа, одно округление в конце. */
@Component
@RequiredArgsConstructor
public class RefundPolicy {

    public record Result(boolean allowed, int percent, BigDecimal amount, long minutesBeforeDeparture, String message) {}

    private final RailwayProperties props;

    /**
     * @param departure отправление со станции посадки
     * @param force     принудительный возврат администратором: всегда 100%
     */
    public Result calculate(BigDecimal total, Instant departure, Instant now, boolean force) {
        long minutes = Duration.between(now, departure).toMinutes();   // отрицательное, если рейс ушёл
        RailwayProperties.Refund cfg = props.refund();

        int percent;
        if (minutes >= cfg.fullHours() * 60L) {
            percent = 100;
        } else if (minutes >= cfg.minHours() * 60L) {
            percent = cfg.partialPercent();
        } else {
            percent = 0;
        }

        if (percent == 0 && !force) {
            String why = minutes < 0
                    ? "Рейс уже отправился со станции посадки"
                    : "До отправления меньше " + cfg.minHours() + " ч";
            return new Result(false, 0, BigDecimal.ZERO.setScale(2), minutes,
                    why + ": возврат запрещён. Администратор может выполнить принудительный возврат (force=true)");
        }
        if (force) {
            percent = 100;
        }

        BigDecimal amount = total.multiply(BigDecimal.valueOf(percent))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        return new Result(true, percent, amount, minutes,
                "Возврат " + percent + "%" + (force ? " (принудительно)" : ""));
    }
}

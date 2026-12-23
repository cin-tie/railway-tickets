package cintie.railway.paymentservice.gateway;

import cintie.railway.paymentservice.common.ApiException;
import cintie.railway.paymentservice.config.PaymentProperties;
import cintie.railway.paymentservice.payment.PaymentDto;
import org.springframework.stereotype.Component;

/**
 * Текущие настройки эмулятора. Начальные значения берутся из application.yml, затем их можно менять
 * на лету. Настройки хранятся в памяти одного экземпляра и при перезапуске сбрасываются.
 */
@Component
public class EmulatorSettings {

    private volatile double failureRate;
    private volatile int delayMinMs;
    private volatile int delayMaxMs;

    public EmulatorSettings(PaymentProperties props) {
        this.failureRate = props.failureRate();
        this.delayMinMs = props.delayMinMs();
        this.delayMaxMs = props.delayMaxMs();
    }

    public double failureRate() {
        return failureRate;
    }

    public int delayMinMs() {
        return delayMinMs;
    }

    public int delayMaxMs() {
        return delayMaxMs;
    }

    public PaymentDto.EmulatorView view() {
        return new PaymentDto.EmulatorView(failureRate, delayMinMs, delayMaxMs);
    }

    /** Частичное обновление: поля со значением null остаются прежними. */
    public synchronized PaymentDto.EmulatorView update(Double rate, Integer min, Integer max) {
        int newMin = min != null ? min : delayMinMs;
        int newMax = max != null ? max : delayMaxMs;
        if (newMin > newMax) {
            throw ApiException.unprocessable("delayMinMs не может быть больше delayMaxMs");
        }
        if (rate != null) {
            failureRate = rate;
        }
        delayMinMs = newMin;
        delayMaxMs = newMax;
        return view();
    }
}

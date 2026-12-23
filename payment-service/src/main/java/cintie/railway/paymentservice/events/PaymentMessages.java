package cintie.railway.paymentservice.events;

import java.math.BigDecimal;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Форматы входящих событий order-service (контракт). Лишние поля игнорируются. */
public final class PaymentMessages {
    private PaymentMessages() {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Reserved(UUID orderId, BigDecimal amount, String currency) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ReservedEvent(String messageId, Reserved payload) {}

    /** amount не указан: вернуть всю сумму платежа. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RefundRequested(UUID orderId, BigDecimal amount, String currency, String reason) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RefundEvent(String messageId, RefundRequested payload) {}
}

package cintie.railway.paymentservice.payment;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public final class PaymentDto {
    private PaymentDto() {}

    public record RefundView(UUID id, BigDecimal amount, String currency, String reason, OffsetDateTime createdAt) {}

    public record Response(UUID id, UUID orderId, BigDecimal amount, String currency, String status,
                           String failureReason, BigDecimal refundedAmount, String processedBy,
                           OffsetDateTime createdAt, OffsetDateTime updatedAt, List<RefundView> refunds) {}

    public record EmulatorView(double failureRate, int delayMinMs, int delayMaxMs) {}

    /** Все поля необязательны: меняются только переданные. */
    public record EmulatorRequest(
            @DecimalMin(value = "0.0", message = "от 0 до 1") @DecimalMax(value = "1.0", message = "от 0 до 1") Double failureRate,
            @Min(0) @Max(5000) Integer delayMinMs,
            @Min(0) @Max(5000) Integer delayMaxMs) {}
}

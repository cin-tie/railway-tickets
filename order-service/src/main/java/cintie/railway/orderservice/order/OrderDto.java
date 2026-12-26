package cintie.railway.orderservice.order;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class OrderDto {
    private OrderDto() {}

    /** Пассажира можно указать только идентификатором: он уже сохранён на учётной записи и прошёл проверку. */
    public record TicketItem(
            @NotNull(message = "обязательное поле") @Min(1) Integer carriageNumber,
            @NotNull(message = "обязательное поле") @Min(1) Integer seatNumber,
            @NotNull(message = "обязательное поле") UUID travelerId) {}

    public record CreateRequest(
            @NotNull(message = "обязательное поле") UUID accountId,
            @NotNull(message = "обязательное поле") Long tripId,
            @NotBlank(message = "обязательное поле") String fromStation,
            @NotBlank(message = "обязательное поле") String toStation,
            @NotEmpty(message = "выберите хотя бы одного пассажира")
            @Size(max = 20) List<@Valid TicketItem> tickets) {}

    /** force: принудительный возврат 100% (только администратор). Тело запроса необязательно. */
    public record CancelRequest(Boolean force) {}

    public record StationView(String code, String name) {}

    public record TicketView(UUID id, String ticketNumber, int carriageNumber, int seatNumber,
                             String carriageType, String category, BigDecimal price, String status,
                             OffsetDateTime issuedAt, UUID travelerId, String passenger,
                             LocalDate birthDate, String phone, String documentType, String documentNumber) {}

    public record HistoryView(String from, String to, String reason, String actor, OffsetDateTime at) {}

    /** history заполняется только в карточке заказа, в списке его нет. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Response(UUID id, UUID accountId, String status, String cancelReason, String createdBy,
                           Long tripId, String trainNumber, StationView from, StationView to,
                           OffsetDateTime departureAt, OffsetDateTime arrivalAt, String contactEmail,
                           BigDecimal totalAmount, BigDecimal refundAmount, String currency,
                           OffsetDateTime expiresAt, OffsetDateTime createdAt,
                           List<TicketView> tickets, List<HistoryView> history) {}
}

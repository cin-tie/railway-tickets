package cintie.railway.notificationservice.notification;

import java.time.OffsetDateTime;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;

public final class NotificationDto {
    private NotificationDto() {}

    /** Текст письма (body) есть только в карточке, в списке его нет. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Response(UUID id, UUID orderId, String kind, String recipient, String subject, String status,
                           int attempts, String error, String sentBy, OffsetDateTime createdAt,
                           OffsetDateTime sentAt, OffsetDateTime nextAttemptAt, String body) {}
}

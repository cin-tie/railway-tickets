package cintie.railway.notificationservice.events;

import java.nio.charset.StandardCharsets;

import cintie.railway.notificationservice.common.Json;
import cintie.railway.notificationservice.notification.NotificationHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationEventListener {

    private final Json json;
    private final NotificationHandler handler;

    @RabbitListener(queues = Events.QUEUE)
    public void onMessage(Message message) {
        String key = message.getMessageProperties().getReceivedRoutingKey();
        String body = new String(message.getBody(), StandardCharsets.UTF_8);

        switch (key) {
            case Events.ORDER_CONFIRMED -> {
                var e = json.read(body, NotificationMessages.ConfirmedEvent.class);
                handler.onConfirmed(e.messageId(), e.payload());
            }
            case Events.ORDER_CANCELLED -> {
                var e = json.read(body, NotificationMessages.CancelledEvent.class);
                handler.onCancelled(e.messageId(), e.payload());
            }
            case Events.ORDER_REFUNDED -> {
                var e = json.read(body, NotificationMessages.RefundedEvent.class);
                handler.onRefunded(e.messageId(), e.payload());
            }
            default -> log.warn("Неизвестный routing key {}, сообщение пропущено", key);
        }
    }
}

package cintie.railway.inventoryservice.events;

import java.nio.charset.StandardCharsets;

import cintie.railway.inventoryservice.common.Json;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderEventListener {

    private final Json json;
    private final OrderEventHandler handler;

    @RabbitListener(queues = Events.ORDER_QUEUE)
    public void onMessage(Message message) {
        String key = message.getMessageProperties().getReceivedRoutingKey();
        String body = new String(message.getBody(), StandardCharsets.UTF_8);

        switch (key) {
            case Events.ORDER_CREATED -> {
                var e = json.read(body, OrderMessages.CreatedEvent.class);
                handler.onCreated(e.messageId(), e.payload());
            }
            case Events.ORDER_CONFIRMED -> {
                var e = json.read(body, OrderMessages.RefEvent.class);
                handler.onConfirmed(e.messageId(), e.payload());
            }
            case Events.ORDER_CANCELLED -> {
                var e = json.read(body, OrderMessages.RefEvent.class);
                handler.onReleased(e.messageId(), e.payload(), "CANCELLED");
            }
            case Events.ORDER_REFUNDED -> {
                var e = json.read(body, OrderMessages.RefEvent.class);
                handler.onReleased(e.messageId(), e.payload(), "REFUNDED");
            }
            default -> log.warn("Неизвестный routing key {}, сообщение пропущено", key);
        }
    }
}

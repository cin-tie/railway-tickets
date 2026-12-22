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
public class TripEventListener {

    private final Json json;
    private final TripEventHandler handler;

    @RabbitListener(queues = Events.TRIP_QUEUE)
    public void onMessage(Message message) {
        String routingKey = message.getMessageProperties().getReceivedRoutingKey();
        String body = new String(message.getBody(), StandardCharsets.UTF_8);

        switch (routingKey) {
            case Events.TRIP_SCHEDULED -> handler.onScheduled(json.read(body, TripMessages.ScheduledEvent.class));
            case Events.TRIP_CANCELLED -> handler.onCancelled(json.read(body, TripMessages.CancelledEvent.class));
            default -> log.warn("Неизвестный routing key {}, сообщение пропущено", routingKey);
        }
    }
}

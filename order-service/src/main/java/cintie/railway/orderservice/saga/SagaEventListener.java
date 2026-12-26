package cintie.railway.orderservice.saga;

import java.nio.charset.StandardCharsets;

import cintie.railway.orderservice.common.Json;
import cintie.railway.orderservice.events.Events;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class SagaEventListener {

    private final Json json;
    private final OrderSagaService saga;

    @RabbitListener(queues = Events.SAGA_QUEUE)
    public void onMessage(Message message) {
        String key = message.getMessageProperties().getReceivedRoutingKey();
        String body = new String(message.getBody(), StandardCharsets.UTF_8);

        switch (key) {
            case Events.SEATS_RESERVED -> {
                var e = json.read(body, SagaMessages.ReservedEvent.class);
                saga.onSeatsReserved(e.messageId(), e.payload());
            }
            case Events.SEATS_REJECTED -> {
                var e = json.read(body, SagaMessages.RejectedEvent.class);
                saga.onSeatsRejected(e.messageId(), e.payload());
            }
            case Events.SEATS_EXPIRED -> {
                var e = json.read(body, SagaMessages.ExpiredEvent.class);
                saga.onSeatsExpired(e.messageId(), e.payload());
            }
            case Events.PAYMENT_COMPLETED -> {
                var e = json.read(body, SagaMessages.CompletedEvent.class);
                saga.onPaymentCompleted(e.messageId(), e.payload());
            }
            case Events.PAYMENT_FAILED -> {
                var e = json.read(body, SagaMessages.FailedEvent.class);
                saga.onPaymentFailed(e.messageId(), e.payload());
            }
            case Events.PAYMENT_REFUNDED -> {
                var e = json.read(body, SagaMessages.RefundedEvent.class);
                saga.onPaymentRefunded(e.messageId(), e.payload());
            }
            case Events.TRIP_CANCELLED -> {
                var e = json.read(body, SagaMessages.TripCancelledEvent.class);
                saga.onTripCancelled(e.messageId(), e.payload());
            }
            default -> log.warn("Неизвестный routing key {}, сообщение пропущено", key);
        }
    }
}

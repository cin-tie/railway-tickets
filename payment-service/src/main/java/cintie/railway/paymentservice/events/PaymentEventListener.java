package cintie.railway.paymentservice.events;

import java.nio.charset.StandardCharsets;

import cintie.railway.paymentservice.common.Json;
import cintie.railway.paymentservice.payment.PaymentHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentEventListener {

    private final Json json;
    private final PaymentHandler handler;

    @RabbitListener(queues = Events.PAYMENT_QUEUE)
    public void onMessage(Message message) {
        String key = message.getMessageProperties().getReceivedRoutingKey();
        String body = new String(message.getBody(), StandardCharsets.UTF_8);

        switch (key) {
            case Events.ORDER_RESERVED -> {
                var e = json.read(body, PaymentMessages.ReservedEvent.class);
                handler.onOrderReserved(e.messageId(), e.payload());
            }
            case Events.ORDER_REFUND_REQUESTED -> {
                var e = json.read(body, PaymentMessages.RefundEvent.class);
                handler.onRefundRequested(e.messageId(), e.payload());
            }
            default -> log.warn("Неизвестный routing key {}, сообщение пропущено", key);
        }
    }
}

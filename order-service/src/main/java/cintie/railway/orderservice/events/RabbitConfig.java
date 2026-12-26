package cintie.railway.orderservice.events;

import java.util.ArrayList;
import java.util.List;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarable;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class RabbitConfig {

    private static final String DEAD_KEY = Events.SAGA_QUEUE + ".dead";

    @Bean
    public TopicExchange railwayEvents() {
        return new TopicExchange(Events.EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(Events.DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    public Queue sagaQueue() {
        return QueueBuilder.durable(Events.SAGA_QUEUE)
                .deadLetterExchange(Events.DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(DEAD_KEY)
                .build();
    }

    @Bean
    public Queue sagaDeadQueue() {
        return QueueBuilder.durable(Events.SAGA_DEAD_QUEUE).build();
    }

    /** Одна очередь, привязанная ко всем событиям, которые двигают заказ. */
    @Bean
    public Declarables sagaBindings(TopicExchange railwayEvents, DirectExchange deadLetterExchange) {
        List<Declarable> list = new ArrayList<>();
        for (String key : List.of(Events.SEATS_RESERVED, Events.SEATS_REJECTED, Events.SEATS_EXPIRED,
                Events.PAYMENT_COMPLETED, Events.PAYMENT_FAILED,
                Events.PAYMENT_REFUNDED, Events.TRIP_CANCELLED)) {
            list.add(BindingBuilder.bind(sagaQueue()).to(railwayEvents).with(key));
        }
        list.add(BindingBuilder.bind(sagaDeadQueue()).to(deadLetterExchange).with(DEAD_KEY));
        return new Declarables(list);
    }
}

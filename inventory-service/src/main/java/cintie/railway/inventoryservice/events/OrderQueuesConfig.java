package cintie.railway.inventoryservice.events;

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

/** Очередь событий заказов со своим «кладбищем». Обмены объявлены в RabbitConfig. */
@Configuration
public class OrderQueuesConfig {

    private static final String DEAD_KEY = Events.ORDER_QUEUE + ".dead";

    @Bean
    public Queue orderEventsQueue() {
        return QueueBuilder.durable(Events.ORDER_QUEUE)
                .deadLetterExchange(Events.DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(DEAD_KEY)
                .build();
    }

    @Bean
    public Queue orderEventsDeadQueue() {
        return QueueBuilder.durable(Events.ORDER_DEAD_QUEUE).build();
    }

    @Bean
    public Declarables orderBindings(TopicExchange railwayEvents, DirectExchange deadLetterExchange) {
        List<Declarable> list = new ArrayList<>();
        for (String key : List.of(Events.ORDER_CREATED, Events.ORDER_CONFIRMED,
                Events.ORDER_CANCELLED, Events.ORDER_REFUNDED)) {
            list.add(BindingBuilder.bind(orderEventsQueue()).to(railwayEvents).with(key));
        }
        list.add(BindingBuilder.bind(orderEventsDeadQueue()).to(deadLetterExchange).with(DEAD_KEY));
        return new Declarables(list);
    }
}

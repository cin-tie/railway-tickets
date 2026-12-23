package cintie.railway.notificationservice.events;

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

    private static final String DEAD_KEY = Events.QUEUE + ".dead";

    @Bean
    public TopicExchange railwayEvents() {
        return new TopicExchange(Events.EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(Events.DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    public Queue notificationQueue() {
        return QueueBuilder.durable(Events.QUEUE)
                .deadLetterExchange(Events.DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(DEAD_KEY)
                .build();
    }

    @Bean
    public Queue notificationDeadQueue() {
        return QueueBuilder.durable(Events.DEAD_QUEUE).build();
    }

    @Bean
    public Declarables notificationBindings(TopicExchange railwayEvents, DirectExchange deadLetterExchange) {
        List<Declarable> list = new ArrayList<>();
        for (String key : List.of(Events.ORDER_CONFIRMED, Events.ORDER_CANCELLED, Events.ORDER_REFUNDED)) {
            list.add(BindingBuilder.bind(notificationQueue()).to(railwayEvents).with(key));
        }
        list.add(BindingBuilder.bind(notificationDeadQueue()).to(deadLetterExchange).with(DEAD_KEY));
        return new Declarables(list);
    }
}

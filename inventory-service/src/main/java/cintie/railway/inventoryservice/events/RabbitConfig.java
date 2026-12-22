package cintie.railway.inventoryservice.events;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    private static final String DEAD_KEY = Events.TRIP_QUEUE + ".dead";

    /** Тот же обмен, что объявляет каталог: параметры совпадают, поэтому повторное объявление безопасно. */
    @Bean
    public TopicExchange railwayEvents() {
        return new TopicExchange(Events.EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(Events.DEAD_LETTER_EXCHANGE, true, false);
    }

    /** Основная очередь. Сообщения, которые не удалось обработать, уходят в DLX, а оттуда в «кладбище». */
    @Bean
    public Queue tripEventsQueue() {
        return QueueBuilder.durable(Events.TRIP_QUEUE)
                .deadLetterExchange(Events.DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(DEAD_KEY)
                .build();
    }

    @Bean
    public Queue tripEventsDeadQueue() {
        return QueueBuilder.durable(Events.TRIP_DEAD_QUEUE).build();
    }

    @Bean
    public Binding bindScheduled() {
        return BindingBuilder.bind(tripEventsQueue()).to(railwayEvents()).with(Events.TRIP_SCHEDULED);
    }

    @Bean
    public Binding bindCancelled() {
        return BindingBuilder.bind(tripEventsQueue()).to(railwayEvents()).with(Events.TRIP_CANCELLED);
    }

    @Bean
    public Binding bindDead() {
        return BindingBuilder.bind(tripEventsDeadQueue()).to(deadLetterExchange()).with(DEAD_KEY);
    }
}

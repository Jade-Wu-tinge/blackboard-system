package com.example.blackboard_system.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMqConfig {

    @Bean
    public TopicExchange systemEventsExchange(@Value("${blackboard.mq.exchange}") String exchangeName) {
        return new TopicExchange(exchangeName, true, false);
    }

    @Bean
    public Queue systemEventsQueue(@Value("${blackboard.mq.queue}") String queueName) {
        return new Queue(queueName, true);
    }

    @Bean
    public Binding systemEventsBinding(Queue systemEventsQueue, TopicExchange systemEventsExchange, @Value("${blackboard.mq.routing-key}") String routingKey) {
        return BindingBuilder.bind(systemEventsQueue).to(systemEventsExchange).with(routingKey);
    }
}

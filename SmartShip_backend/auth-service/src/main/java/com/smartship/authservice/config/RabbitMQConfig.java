package com.smartship.authservice.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String EVENTS_EXCHANGE = "smartship.events";
    public static final String DLX_EXCHANGE = "smartship.dlx";

    public static final String PROFILE_CREATE_QUEUE = "user.profile.create.queue";
    public static final String PROFILE_UPDATE_QUEUE = "user.profile.update.queue";
    public static final String USER_STATUS_CHANGED_QUEUE = "auth.user.status.changed.queue";

    public static final String RK_USER_REGISTERED = "user.registered";
    public static final String RK_USER_UPDATED = "user.updated";
    public static final String RK_USER_STATUS_CHANGED = "user.status.changed";

    @Bean
    public TopicExchange smartshipEventsExchange() {
        return new TopicExchange(EVENTS_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(DLX_EXCHANGE, true, false);
    }

    @Bean
    public Queue profileCreateQueue() {
        return QueueBuilder.durable(PROFILE_CREATE_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", PROFILE_CREATE_QUEUE + ".dlq")
                .build();
    }

    @Bean
    public Queue profileUpdateQueue() {
        return QueueBuilder.durable(PROFILE_UPDATE_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", PROFILE_UPDATE_QUEUE + ".dlq")
                .build();
    }

    @Bean
    public Queue userStatusChangedQueue() {
        return QueueBuilder.durable(USER_STATUS_CHANGED_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", USER_STATUS_CHANGED_QUEUE + ".dlq")
                .build();
    }

    @Bean
    public Queue userStatusChangedDlq() {
        return QueueBuilder.durable(USER_STATUS_CHANGED_QUEUE + ".dlq").build();
    }

    @Bean
    public Binding profileCreateBinding(Queue profileCreateQueue, TopicExchange smartshipEventsExchange) {
        return BindingBuilder.bind(profileCreateQueue).to(smartshipEventsExchange).with(RK_USER_REGISTERED);
    }

    @Bean
    public Binding profileUpdateBinding(Queue profileUpdateQueue, TopicExchange smartshipEventsExchange) {
        return BindingBuilder.bind(profileUpdateQueue).to(smartshipEventsExchange).with(RK_USER_UPDATED);
    }

    @Bean
    public Binding userStatusChangedBinding(Queue userStatusChangedQueue, TopicExchange smartshipEventsExchange) {
        return BindingBuilder.bind(userStatusChangedQueue).to(smartshipEventsExchange).with(RK_USER_STATUS_CHANGED);
    }

    @Bean
    public Binding userStatusChangedDlqBinding(Queue userStatusChangedDlq, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(userStatusChangedDlq).to(deadLetterExchange).with(USER_STATUS_CHANGED_QUEUE + ".dlq");
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}

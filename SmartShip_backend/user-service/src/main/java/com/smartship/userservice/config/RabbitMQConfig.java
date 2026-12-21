package com.smartship.userservice.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String EVENTS_EXCHANGE = "smartship.events";
    public static final String DLX_EXCHANGE = "smartship.dlx";

    public static final String PROFILE_QUEUE = "user.profile.create.queue";
    public static final String PROFILE_UPDATE_QUEUE = "user.profile.update.queue";
    public static final String POINTS_AWARD_QUEUE = "user.points.award.queue";

    public static final String RK_USER_REGISTERED = "user.registered";
    public static final String RK_USER_UPDATED = "user.updated";
    public static final String RK_USER_STATUS_CHANGED = "user.status.changed";
    public static final String RK_POINTS_AWARDED = "points.awarded";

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
        return QueueBuilder.durable(PROFILE_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", PROFILE_QUEUE + ".dlq")
                .build();
    }

    @Bean
    public Queue profileCreateDlq() {
        return QueueBuilder.durable(PROFILE_QUEUE + ".dlq").build();
    }

    @Bean
    public Queue profileUpdateQueue() {
        return QueueBuilder.durable(PROFILE_UPDATE_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", PROFILE_UPDATE_QUEUE + ".dlq")
                .build();
    }

    @Bean
    public Queue profileUpdateDlq() {
        return QueueBuilder.durable(PROFILE_UPDATE_QUEUE + ".dlq").build();
    }

    @Bean
    public Queue pointsAwardQueue() {
        return QueueBuilder.durable(POINTS_AWARD_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", POINTS_AWARD_QUEUE + ".dlq")
                .build();
    }

    @Bean
    public Queue pointsAwardDlq() {
        return QueueBuilder.durable(POINTS_AWARD_QUEUE + ".dlq").build();
    }

    @Bean
    public Binding profileCreateBinding(Queue profileCreateQueue, TopicExchange smartshipEventsExchange) {
        return BindingBuilder.bind(profileCreateQueue).to(smartshipEventsExchange).with(RK_USER_REGISTERED);
    }

    @Bean
    public Binding profileCreateDlqBinding(Queue profileCreateDlq, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(profileCreateDlq).to(deadLetterExchange).with(PROFILE_QUEUE + ".dlq");
    }

    @Bean
    public Binding profileUpdateBinding(Queue profileUpdateQueue, TopicExchange smartshipEventsExchange) {
        return BindingBuilder.bind(profileUpdateQueue).to(smartshipEventsExchange).with(RK_USER_UPDATED);
    }

    @Bean
    public Binding profileUpdateDlqBinding(Queue profileUpdateDlq, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(profileUpdateDlq).to(deadLetterExchange).with(PROFILE_UPDATE_QUEUE + ".dlq");
    }

    @Bean
    public Binding pointsAwardBinding(Queue pointsAwardQueue, TopicExchange smartshipEventsExchange) {
        return BindingBuilder.bind(pointsAwardQueue).to(smartshipEventsExchange).with(RK_POINTS_AWARDED);
    }

    @Bean
    public Binding pointsAwardDlqBinding(Queue pointsAwardDlq, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(pointsAwardDlq).to(deadLetterExchange).with(POINTS_AWARD_QUEUE + ".dlq");
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}

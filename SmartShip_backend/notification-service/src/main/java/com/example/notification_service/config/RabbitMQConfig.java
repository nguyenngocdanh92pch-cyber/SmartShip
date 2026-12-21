package com.example.notification_service.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String EVENTS_EXCHANGE = "smartship.events";
    public static final String DLX_EXCHANGE = "smartship.dlx";
    public static final String NOTIFICATION_SEND_QUEUE = "notification.send.queue";
    public static final String RK_NOTIFICATION_SEND = "notification.send";

    @Bean
    public TopicExchange smartshipEventsExchange() {
        return new TopicExchange(EVENTS_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(DLX_EXCHANGE, true, false);
    }

    @Bean
    public Queue notificationSendQueue() {
        return QueueBuilder.durable(NOTIFICATION_SEND_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", NOTIFICATION_SEND_QUEUE + ".dlq")
                .build();
    }

    @Bean
    public Queue notificationSendDlq() {
        return QueueBuilder.durable(NOTIFICATION_SEND_QUEUE + ".dlq").build();
    }

    @Bean
    public Binding notificationSendBinding(Queue notificationSendQueue, TopicExchange smartshipEventsExchange) {
        return BindingBuilder.bind(notificationSendQueue).to(smartshipEventsExchange).with(RK_NOTIFICATION_SEND);
    }

    @Bean
    public Binding notificationSendDlqBinding(Queue notificationSendDlq, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(notificationSendDlq).to(deadLetterExchange).with(NOTIFICATION_SEND_QUEUE + ".dlq");
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}

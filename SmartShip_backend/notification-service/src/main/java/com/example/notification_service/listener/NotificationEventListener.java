package com.example.notification_service.listener;

import com.example.notification_service.config.RabbitMQConfig;
import com.example.notification_service.dto.NotificationRequest;
import com.example.notification_service.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationEventListener {

    private final NotificationService notificationService;

    @RabbitListener(queues = RabbitMQConfig.NOTIFICATION_SEND_QUEUE)
    public void onNotificationEvent(Map<String, Object> payload) {
        if (payload == null || payload.get("title") == null || payload.get("body") == null) {
            throw new AmqpRejectAndDontRequeueException("Malformed notification event payload");
        }
        NotificationRequest req = NotificationRequest.builder()
                .title(payload.get("title").toString())
                .body(payload.get("body").toString())
                .topic(payload.get("topic") != null ? payload.get("topic").toString() : null)
                .targetToken(payload.get("targetToken") != null ? payload.get("targetToken").toString() : null)
                .userId(payload.get("userId") != null ? Long.valueOf(payload.get("userId").toString()) : null)
                .build();
        notificationService.sendPushNotification(req);
    }
}

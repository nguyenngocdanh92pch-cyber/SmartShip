package vn.edu.shipmentservice.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.shipmentservice.config.RabbitMQConfig;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component
public class ShipmentEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public ShipmentEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishPointsAwarded(String eventId, Long userId, int points, boolean incrementOrderCount) {
        if (userId == null || points <= 0) {
            return;
        }
        Map<String, Object> payload = new HashMap<>();
        payload.put("eventId", eventId);
        payload.put("userId", userId);
        payload.put("points", points);
        payload.put("incrementOrderCount", incrementOrderCount);

        runAfterCommit(() -> {
            try {
                rabbitTemplate.convertAndSend(RabbitMQConfig.EVENTS_EXCHANGE, RabbitMQConfig.RK_POINTS_AWARDED, payload);
                log.info("Published points.awarded eventId={} userId={} points={}", eventId, userId, points);
            } catch (Exception ex) {
                log.error("Failed to publish points.awarded eventId={}: {}", eventId, ex.getMessage());
            }
        });
    }

    public void publishNotification(Long userId, String topic, String title, String body) {
        Map<String, Object> payload = new HashMap<>();
        if (userId != null) {
            payload.put("userId", userId);
        }
        if (topic != null) {
            payload.put("topic", topic);
        }
        payload.put("title", title);
        payload.put("body", body);

        runAfterCommit(() -> {
            try {
                rabbitTemplate.convertAndSend(RabbitMQConfig.EVENTS_EXCHANGE, RabbitMQConfig.RK_NOTIFICATION_SEND, payload);
                log.info("Published notification.send topic={} userId={}", topic, userId);
            } catch (Exception ex) {
                log.error("Failed to publish notification.send: {}", ex.getMessage());
            }
        });
    }

    private void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}

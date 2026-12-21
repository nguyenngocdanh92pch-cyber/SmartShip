package com.smartship.location_service.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartship.location_service.service.LocationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.PatternTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

@Slf4j
@Configuration
@RequiredArgsConstructor
public class RedisSubscriber {

    private static final Pattern SAFE_DRIVER_ID = Pattern.compile("^[A-Za-z0-9_-]{1,64}$");

    private final SimpMessagingTemplate messagingTemplate;
    private final ObjectMapper objectMapper;

    @Bean
    public RedisMessageListenerContainer container(RedisConnectionFactory connectionFactory) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);

        container.addMessageListener((message, pattern) -> {
            try {
                String jsonPayload = new String(message.getBody(), StandardCharsets.UTF_8);
                JsonNode node = objectMapper.readTree(jsonPayload);
                JsonNode driverIdNode = node.get("driverId");
                if (driverIdNode == null || driverIdNode.isNull()) {
                    log.warn("Dropped GPS message without driverId");
                    return;
                }
                String driverId = driverIdNode.asText();
                if (!SAFE_DRIVER_ID.matcher(driverId).matches()) {
                    log.warn("Dropped GPS message with unsafe driverId");
                    return;
                }
                messagingTemplate.convertAndSend("/topic/driver/" + driverId, jsonPayload);
            } catch (Exception ex) {
                log.error("Failed to forward Redis GPS update to WebSocket: {}", ex.getMessage());
            }
        }, new PatternTopic(LocationService.CHANNEL_DRIVER_LOCATION));

        return container;
    }
}

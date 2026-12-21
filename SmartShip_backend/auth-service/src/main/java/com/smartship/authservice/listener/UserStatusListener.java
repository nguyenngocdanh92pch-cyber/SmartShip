package com.smartship.authservice.listener;

import com.smartship.authservice.config.RabbitMQConfig;
import com.smartship.authservice.dto.UserStatusChangedEvent;
import com.smartship.authservice.service.AuthService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class UserStatusListener {

    private final AuthService authService;

    public UserStatusListener(AuthService authService) {
        this.authService = authService;
    }

    @RabbitListener(queues = RabbitMQConfig.USER_STATUS_CHANGED_QUEUE)
    public void onUserStatusChanged(UserStatusChangedEvent event) {
        if (event == null || event.getUserId() == null || event.getStatus() == null) {
            log.warn("Ignoring malformed UserStatusChangedEvent: {}", event);
            return;
        }
        authService.syncAccountStatus(event.getUserId(), event.getStatus());
    }
}

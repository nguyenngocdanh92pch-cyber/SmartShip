package com.example.notification_service;

import com.example.notification_service.config.FirebaseConfig;
import com.example.notification_service.dto.NotificationRequest;
import com.example.notification_service.dto.PromotionSendRequest;
import com.example.notification_service.entity.CampaignHistory;
import com.example.notification_service.entity.NotificationLog;
import com.example.notification_service.repository.CampaignHistoryRepository;
import com.example.notification_service.repository.NotificationRepository;
import com.example.notification_service.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DemoApplicationTests {

    @Mock private NotificationRepository notificationRepository;
    @Mock private CampaignHistoryRepository campaignHistoryRepository;
    @Mock private RestClient userServiceRestClient;
    @Mock private FirebaseConfig firebaseConfig;

    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        notificationService = new NotificationService(
                notificationRepository, campaignHistoryRepository, userServiceRestClient, firebaseConfig);
    }

    @Test
    void markAsRead_shouldRejectNonOwnerAndMissingNotification() {
        NotificationLog logEntry = NotificationLog.builder().id(10L).userId(5L).isRead(false).build();
        when(notificationRepository.findById(10L)).thenReturn(Optional.of(logEntry));
        when(notificationRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> notificationService.markAsRead(10L, 999L))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.FORBIDDEN);

        assertThatThrownBy(() -> notificationService.markAsRead(99L, 5L))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.NOT_FOUND);

        notificationService.markAsRead(10L, 5L);
        assertThat(logEntry.isRead()).isTrue();
        verify(notificationRepository).save(logEntry);
    }

    @Test
    void sendPushNotification_shouldRequireTargetTokenOrTopic() {
        NotificationRequest req = NotificationRequest.builder().title("Hi").body("Body").build();
        assertThatThrownBy(() -> notificationService.sendPushNotification(req))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void sendPromotionCampaign_shouldTransitionPendingToSent() {
        when(firebaseConfig.isInitialized()).thenReturn(false);
        when(userServiceRestClient.get()).thenThrow(new RuntimeException("offline"));
        when(campaignHistoryRepository.save(any(CampaignHistory.class))).thenAnswer(inv -> inv.getArgument(0));

        PromotionSendRequest req = new PromotionSendRequest();
        req.setTitle("Flash Sale");
        req.setBody("Giam 20%");
        req.setTarget("ALL_SENDERS");

        CampaignHistory result = notificationService.sendPromotionCampaign(req);
        assertThat(result.getStatus()).isEqualTo("SENT");
        verify(campaignHistoryRepository, times(2)).save(any(CampaignHistory.class));
    }
}

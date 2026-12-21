package com.example.notification_service.service;

import com.example.notification_service.config.FirebaseConfig;
import com.example.notification_service.dto.NotificationRequest;
import com.example.notification_service.dto.PromotionSendRequest;
import com.example.notification_service.entity.CampaignHistory;
import com.example.notification_service.entity.NotificationLog;
import com.example.notification_service.repository.CampaignHistoryRepository;
import com.example.notification_service.repository.NotificationRepository;
import com.google.firebase.messaging.AndroidConfig;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.Notification;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
public class NotificationService {

    private final NotificationRepository repository;
    private final CampaignHistoryRepository campaignHistoryRepository;
    private final RestClient userServiceRestClient;
    private final FirebaseConfig firebaseConfig;

    public NotificationService(
            NotificationRepository repository,
            CampaignHistoryRepository campaignHistoryRepository,
            @Qualifier("userServiceRestClient") RestClient userServiceRestClient,
            FirebaseConfig firebaseConfig) {
        this.repository = repository;
        this.campaignHistoryRepository = campaignHistoryRepository;
        this.userServiceRestClient = userServiceRestClient;
        this.firebaseConfig = firebaseConfig;
    }

    public void sendPushNotification(NotificationRequest request) {
        boolean hasToken = request.getTargetToken() != null && !request.getTargetToken().isBlank();
        boolean hasTopic = request.getTopic() != null && !request.getTopic().isBlank();
        if (!hasToken && !hasTopic) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Phải cung cấp targetToken hoặc topic");
        }

        sendToFirebase(request.getTitle(), request.getBody(),
                hasToken ? request.getTargetToken() : null,
                hasToken ? null : request.getTopic());

        if (request.getUserId() != null) {
            NotificationLog entry = NotificationLog.builder()
                    .userId(request.getUserId())
                    .isRead(false)
                    .targetToken(hasTopic ? "TOPIC:" + request.getTopic() : "TOKEN")
                    .title(request.getTitle())
                    .body(request.getBody())
                    .sentAt(LocalDateTime.now())
                    .build();
            repository.save(entry);
        } else if (hasTopic) {
            persistTopicLogsInBatch(request.getTopic(), request.getTitle(), request.getBody());
        }
    }

    @Transactional
    public CampaignHistory sendPromotionCampaign(PromotionSendRequest request) {
        CampaignHistory history = new CampaignHistory();
        history.setTitle(request.getTitle().trim());
        history.setBody(request.getBody().trim());
        history.setTargetAudience(request.getTarget());
        history.setStatus("PENDING");
        history = campaignHistoryRepository.save(history);

        try {
            sendToFirebase(history.getTitle(), history.getBody(), null, request.getTarget());
            persistTopicLogsInBatch(request.getTarget(), history.getTitle(), history.getBody());
            history.setStatus("SENT");
            return campaignHistoryRepository.save(history);
        } catch (Exception ex) {
            history.setStatus("FAILED");
            campaignHistoryRepository.save(history);
            log.error("Failed to send promotion campaign id={}: {}", history.getId(), ex.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Gửi chiến dịch thông báo thất bại");
        }
    }

    @Transactional
    public void markAsRead(Long logId, Long requesterId) {
        NotificationLog entry = repository.findById(logId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy thông báo"));
        if (entry.getUserId() == null || !entry.getUserId().equals(requesterId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền thao tác thông báo này");
        }
        entry.setRead(true);
        repository.save(entry);
    }

    protected void sendToFirebase(String title, String body, String token, String topic) {
        if (!firebaseConfig.isInitialized()) {
            log.warn("Firebase not initialized; skipping live push for topic={} title={}", topic, title);
            return;
        }
        Message.Builder builder = Message.builder()
                .setNotification(Notification.builder().setTitle(title).setBody(body).build())
                .setAndroidConfig(AndroidConfig.builder().setPriority(AndroidConfig.Priority.HIGH).build());
        if (token != null) {
            builder.setToken(token);
        } else {
            builder.setTopic(topic);
        }
        try {
            String messageId = FirebaseMessaging.getInstance().send(builder.build());
            log.info("Sent FCM message id={}", messageId);
        } catch (FirebaseMessagingException ex) {
            log.error("FCM send failed: {}", ex.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Không thể gửi thông báo Firebase");
        }
    }

    private void persistTopicLogsInBatch(String topic, String title, String body) {
        if (!List.of("ALL_SENDERS", "ALL_DRIVERS", "DIAMOND_SENDERS").contains(topic)) {
            return;
        }
        try {
            List<Long> userIds = userServiceRestClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/internal/users/ids-by-topic")
                            .queryParam("topic", topic)
                            .build())
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            if (userIds != null && !userIds.isEmpty()) {
                LocalDateTime now = LocalDateTime.now();
                List<NotificationLog> logs = userIds.stream()
                        .map(uid -> NotificationLog.builder()
                                .userId(uid)
                                .isRead(false)
                                .targetToken("TOPIC:" + topic)
                                .title(title)
                                .body(body)
                                .sentAt(now)
                                .build())
                        .toList();
                repository.saveAll(logs);
                log.info("Batch-saved {} notification logs for topic={}", logs.size(), topic);
            }
        } catch (Exception ex) {
            log.error("Failed to fetch userIds for topic={} from user-service: {}", topic, ex.getMessage());
        }
    }
}

package com.example.notification_service.dto;

import com.example.notification_service.entity.NotificationLog;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class NotificationLogResponse {
    private Long id;
    private Long userId;
    @JsonProperty("isRead")
    private boolean read;
    private String title;
    private String body;
    private LocalDateTime sentAt;

    public static NotificationLogResponse fromEntity(NotificationLog log) {
        return NotificationLogResponse.builder()
                .id(log.getId())
                .userId(log.getUserId())
                .read(log.isRead())
                .title(log.getTitle())
                .body(log.getBody())
                .sentAt(log.getSentAt())
                .build();
    }
}

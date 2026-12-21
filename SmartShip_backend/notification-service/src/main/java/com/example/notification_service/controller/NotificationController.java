package com.example.notification_service.controller;

import com.example.notification_service.dto.NotificationLogResponse;
import com.example.notification_service.dto.NotificationRequest;
import com.example.notification_service.repository.NotificationRepository;
import com.example.notification_service.security.SmartShipPrincipal;
import com.example.notification_service.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final NotificationRepository notificationRepository;

    @PostMapping("/send")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> sendNotification(@Valid @RequestBody NotificationRequest request) {
        notificationService.sendPushNotification(request);
        return ResponseEntity.ok(Map.of("message", "Đã gửi thông báo thành công!"));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<Map<String, Integer>> getUnreadCount(@AuthenticationPrincipal SmartShipPrincipal principal) {
        int count = notificationRepository.countByUserIdAndIsReadFalse(principal.userId());
        return ResponseEntity.ok(Map.of("unreadCount", count));
    }

    @GetMapping("/me")
    public ResponseEntity<List<NotificationLogResponse>> getMyNotifications(
            @AuthenticationPrincipal SmartShipPrincipal principal) {
        List<NotificationLogResponse> list = notificationRepository
                .findByUserIdOrderBySentAtDesc(principal.userId()).stream()
                .map(NotificationLogResponse::fromEntity)
                .toList();
        return ResponseEntity.ok(list);
    }

    @PutMapping("/{logId}/read")
    public ResponseEntity<Map<String, String>> markAsRead(
            @AuthenticationPrincipal SmartShipPrincipal principal,
            @PathVariable Long logId) {
        notificationService.markAsRead(logId, principal.userId());
        return ResponseEntity.ok(Map.of("message", "Đã đánh dấu đọc"));
    }
}

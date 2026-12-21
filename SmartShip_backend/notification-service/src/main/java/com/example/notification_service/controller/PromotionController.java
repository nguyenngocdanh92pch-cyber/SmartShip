package com.example.notification_service.controller;

import com.example.notification_service.dto.PromotionSendRequest;
import com.example.notification_service.entity.CampaignHistory;
import com.example.notification_service.repository.CampaignHistoryRepository;
import com.example.notification_service.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/promotions")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class PromotionController {

    private final CampaignHistoryRepository historyRepository;
    private final NotificationService notificationService;

    @GetMapping("/history")
    public ResponseEntity<List<CampaignHistory>> getHistory() {
        return ResponseEntity.ok(historyRepository.findAllByOrderByCreatedAtDesc());
    }

    @PostMapping("/send")
    public ResponseEntity<CampaignHistory> sendPromotion(@Valid @RequestBody PromotionSendRequest request) {
        return ResponseEntity.ok(notificationService.sendPromotionCampaign(request));
    }
}

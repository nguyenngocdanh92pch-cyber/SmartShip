package com.smartship.userservice.controller;

import com.smartship.userservice.entity.UserProfile;
import com.smartship.userservice.exception.BusinessException;
import com.smartship.userservice.repository.UserProfileRepository;
import com.smartship.userservice.service.UserProfileService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Validated
@RestController
@RequestMapping("/internal/users")
@PreAuthorize("hasRole('INTERNAL')")
public class InternalUserController {

    private final UserProfileService profileService;
    private final UserProfileRepository userProfileRepository;

    public InternalUserController(UserProfileService profileService, UserProfileRepository userProfileRepository) {
        this.profileService = profileService;
        this.userProfileRepository = userProfileRepository;
    }

    @GetMapping("/status/{userId}")
    public ResponseEntity<String> checkProfileStatus(@PathVariable Long userId) {
        UserProfile profile = profileService.getProfile(userId);
        if (profile == null || profile.getStatus() == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("NOT_FOUND");
        }
        return ResponseEntity.ok(profile.getStatus());
    }

    @GetMapping("/ids-by-topic")
    public ResponseEntity<List<Long>> getUserIdsByTopic(@RequestParam String topic) {
        List<Long> ids = switch (topic.toUpperCase()) {
            case "ALL_SENDERS" -> userProfileRepository.findSenderIds();
            case "ALL_DRIVERS" -> userProfileRepository.findDriverIds();
            case "DIAMOND_SENDERS" -> userProfileRepository.findVipSenderIds();
            default -> throw new BusinessException(HttpStatus.BAD_REQUEST, "Topic không hợp lệ: " + topic);
        };
        return ResponseEntity.ok(ids);
    }

    @PostMapping("/{userId}/add-points")
    public ResponseEntity<Map<String, String>> addPoints(
            @PathVariable Long userId,
            @RequestParam @Positive @Max(100000) int points,
            @RequestParam(required = false) String eventId) {
        profileService.addRewardPoints(userId, points, false, eventId);
        return ResponseEntity.ok(Map.of("message", "Đã cộng điểm thành công"));
    }
}

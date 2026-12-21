package com.smartship.userservice.controller;

import com.smartship.userservice.dto.RejectDriverRequest;
import com.smartship.userservice.dto.TierConfigRequest;
import com.smartship.userservice.dto.UpdateKycRequest;
import com.smartship.userservice.dto.UpdateProfileRequest;
import com.smartship.userservice.dto.UserProfileResponse;
import com.smartship.userservice.entity.UserProfile;
import com.smartship.userservice.security.SmartShipPrincipal;
import com.smartship.userservice.service.GcsService;
import com.smartship.userservice.service.UserProfileService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/users")
public class UserProfileController {

    private final UserProfileService profileService;
    private final GcsService gcsService;

    public UserProfileController(UserProfileService profileService, GcsService gcsService) {
        this.profileService = profileService;
        this.gcsService = gcsService;
    }

    @PostMapping(value = "/upload-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, String>> uploadImage(@RequestParam("file") MultipartFile file) throws IOException {
        String url = gcsService.uploadFile(file);
        return ResponseEntity.ok(Map.of("url", url));
    }

    @PutMapping("/me")
    public ResponseEntity<UserProfileResponse> updateProfile(
            @AuthenticationPrincipal SmartShipPrincipal principal,
            @Valid @RequestBody UpdateProfileRequest request) {
        UserProfile updated = profileService.updateMyProfile(principal.userId(), request);
        return ResponseEntity.ok(UserProfileResponse.fromEntity(updated));
    }

    @PutMapping("/me/kyc")
    @PreAuthorize("hasRole('DRIVER')")
    public ResponseEntity<UserProfileResponse> updateMyKyc(
            @AuthenticationPrincipal SmartShipPrincipal principal,
            @Valid @RequestBody UpdateKycRequest request) {
        UserProfile updated = profileService.updateMyKyc(principal.userId(), request);
        return ResponseEntity.ok(UserProfileResponse.fromEntity(updated));
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> getCurrentUserProfile(
            @AuthenticationPrincipal SmartShipPrincipal principal) {
        UserProfile profile = profileService.getProfile(principal.userId());
        if (profile == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(UserProfileResponse.fromEntity(profile));
    }

    @GetMapping("/customers")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Page<UserProfileResponse>> getAllCustomers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return ResponseEntity.ok(profileService.getUsersByRole("SENDER", pageable).map(UserProfileResponse::fromEntity));
    }

    @GetMapping("/drivers")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Page<UserProfileResponse>> getAllDrivers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return ResponseEntity.ok(profileService.getUsersByRole("DRIVER", pageable).map(UserProfileResponse::fromEntity));
    }

    @GetMapping("/dashboard-stats")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> getDashboardStats() {
        return ResponseEntity.ok(profileService.getDashboardStats());
    }

    @PutMapping("/admin/tiers/apply-mass-update")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> updateTiersAndApplyToAll(
            @Valid @RequestBody List<@Valid TierConfigRequest> tierConfigs) {
        profileService.updateTierConfigsAndApply(tierConfigs);
        return ResponseEntity.ok(Map.of("message", "Cập nhật quy tắc và làm mới thứ hạng toàn hệ thống thành công!"));
    }

    @PutMapping("/admin/drivers/{userId}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> approveDriver(@PathVariable Long userId) {
        profileService.updateDriverStatus(userId, "ACTIVE");
        return ResponseEntity.ok(Map.of("message", "Đã duyệt đối tác tài xế thành công!"));
    }

    @PutMapping("/admin/drivers/{userId}/lock")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> lockDriver(@PathVariable Long userId) {
        profileService.updateDriverStatus(userId, "LOCKED");
        return ResponseEntity.ok(Map.of("message", "Đã khóa tài khoản tài xế!"));
    }

    @PutMapping("/admin/drivers/{userId}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> rejectDriver(
            @PathVariable Long userId,
            @Valid @RequestBody(required = false) RejectDriverRequest request) {
        String reason = request != null ? request.getReason() : null;
        profileService.rejectDriver(userId, reason);
        return ResponseEntity.ok(Map.of(
                "message", "Đã từ chối hồ sơ đối tác tài xế!",
                "status", "REJECTED"
        ));
    }
}

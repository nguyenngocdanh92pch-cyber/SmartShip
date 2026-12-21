package com.smartship.userservice.controller;

import com.smartship.userservice.dto.TierConfigRequest;
import com.smartship.userservice.entity.TierConfig;
import com.smartship.userservice.repository.TierConfigRepository;
import com.smartship.userservice.service.UserProfileService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/users/admin/tier-configs")
@PreAuthorize("hasRole('ADMIN')")
public class TierConfigController {

    private final TierConfigRepository configRepository;
    private final UserProfileService profileService;

    public TierConfigController(TierConfigRepository configRepository, UserProfileService profileService) {
        this.configRepository = configRepository;
        this.profileService = profileService;
    }

    @GetMapping
    public ResponseEntity<List<TierConfig>> getAllConfigs() {
        return ResponseEntity.ok(configRepository.findAll());
    }

    @PutMapping("/update")
    public ResponseEntity<Map<String, String>> updateConfigs(
            @Valid @RequestBody List<@Valid TierConfigRequest> configs) {
        profileService.updateTierConfigsAndApply(configs);
        return ResponseEntity.ok(Map.of("message", "Cập nhật mốc điểm và đồng bộ hạng thành công!"));
    }
}

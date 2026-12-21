package com.smartship.location_service.controller;

import com.smartship.location_service.dto.LocationUpdateRequest;
import com.smartship.location_service.security.SmartShipPrincipal;
import com.smartship.location_service.service.LocationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/location")
@RequiredArgsConstructor
public class LocationController {

    private final LocationService locationService;

    @PostMapping("/update")
    @PreAuthorize("hasRole('DRIVER')")
    public ResponseEntity<Map<String, String>> updateLocation(
            @AuthenticationPrincipal SmartShipPrincipal principal,
            @Valid @RequestBody LocationUpdateRequest request) {
        locationService.processLocationUpdate(String.valueOf(principal.userId()), request);
        return ResponseEntity.ok(Map.of("message", "Cập nhật vị trí thành công"));
    }
}

package com.smartship.location_service.controller;

import com.smartship.location_service.service.LocationService;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@Validated
@RestController
@RequestMapping("/internal/location")
@PreAuthorize("hasRole('INTERNAL')")
@RequiredArgsConstructor
public class LocationSettingsController {

    private final LocationService locationService;

    @GetMapping("/geofence-check")
    public ResponseEntity<BigDecimal> checkGeofence(
            @RequestParam @DecimalMin("-180.0") @DecimalMax("180.0") double lng,
            @RequestParam @DecimalMin("-90.0") @DecimalMax("90.0") double lat) {
        return ResponseEntity.ok(locationService.checkGeofenceSurcharge(lng, lat));
    }
}

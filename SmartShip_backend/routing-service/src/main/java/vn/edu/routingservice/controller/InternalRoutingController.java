package vn.edu.routingservice.controller;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.routingservice.service.RoutingService;

@Validated
@RestController
@RequestMapping("/internal/routing")
@PreAuthorize("hasRole('INTERNAL')")
@RequiredArgsConstructor
public class InternalRoutingController {

    private final RoutingService routingService;

    @GetMapping("/estimate")
    public ResponseEntity<RoutingService.RouteEstimate> estimateInternal(
            @RequestParam @DecimalMin("-180.0") @DecimalMax("180.0") double originLng,
            @RequestParam @DecimalMin("-90.0") @DecimalMax("90.0") double originLat,
            @RequestParam @DecimalMin("-180.0") @DecimalMax("180.0") double destLng,
            @RequestParam @DecimalMin("-90.0") @DecimalMax("90.0") double destLat,
            @RequestParam @NotBlank @Pattern(regexp = "^(MOTORBIKE|BIKE|VAN|TRUCK|CAR)$", flags = Pattern.Flag.CASE_INSENSITIVE) String vehicleType) {
        return ResponseEntity.ok(routingService.calculateDistanceAndCost(
                originLng, originLat, destLng, destLat, vehicleType));
    }
}

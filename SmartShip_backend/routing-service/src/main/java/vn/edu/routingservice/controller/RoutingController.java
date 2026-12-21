package vn.edu.routingservice.controller;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import vn.edu.routingservice.service.RoutingService;

@Validated
@RestController
@RequestMapping("/routing")
@RequiredArgsConstructor
public class RoutingController {

    private final RoutingService routingService;

    @GetMapping("/estimate")
    @PreAuthorize("hasAnyRole('SENDER','ADMIN')")
    public ResponseEntity<RoutingService.RouteEstimate> estimateRoute(
            @RequestParam @DecimalMin("-180.0") @DecimalMax("180.0") double originLng,
            @RequestParam @DecimalMin("-90.0") @DecimalMax("90.0") double originLat,
            @RequestParam @DecimalMin("-180.0") @DecimalMax("180.0") double destLng,
            @RequestParam @DecimalMin("-90.0") @DecimalMax("90.0") double destLat,
            @RequestParam @NotBlank @Pattern(regexp = "^(MOTORBIKE|BIKE|VAN|TRUCK|CAR)$", flags = Pattern.Flag.CASE_INSENSITIVE, message = "Loại xe không hợp lệ") String vehicleType) {
        return ResponseEntity.ok(routingService.calculateDistanceAndCost(
                originLng, originLat, destLng, destLat, vehicleType));
    }

    @GetMapping("/driver/estimate")
    @PreAuthorize("hasAnyRole('DRIVER','ADMIN')")
    public ResponseEntity<RoutingService.RouteEstimate> estimateRouteForDriver(
            @RequestParam @DecimalMin("-180.0") @DecimalMax("180.0") double originLng,
            @RequestParam @DecimalMin("-90.0") @DecimalMax("90.0") double originLat,
            @RequestParam @DecimalMin("-180.0") @DecimalMax("180.0") double destLng,
            @RequestParam @DecimalMin("-90.0") @DecimalMax("90.0") double destLat) {
        return ResponseEntity.ok(routingService.calculateDistanceForDriver(
                originLng, originLat, destLng, destLat));
    }

    @GetMapping("/optimize")
    @PreAuthorize("hasAnyRole('DRIVER','ADMIN')")
    public ResponseEntity<RoutingService.DirectionsRoute> optimizeRoute(
            @RequestParam @NotBlank String coordinates) {
        return ResponseEntity.ok(routingService.optimizeDriverRoute(coordinates));
    }
}

package com.smartship.location_service.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartship.location_service.dto.LocationUpdateRequest;
import com.smartship.location_service.entity.LocationRecord;
import com.smartship.location_service.repository.LocationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class LocationService {

    public static final String CHANNEL_DRIVER_LOCATION = "driver-location-channel";

    // Real HCMC high-demand geofence zones (Tan Son Nhat Airport & Mien Dong Bus Station)
    private static final double TSN_LAT = 10.8185;
    private static final double TSN_LNG = 106.6588;
    private static final double TSN_RADIUS_KM = 1.5;

    private static final double BXM_LAT = 10.8143;
    private static final double BXM_LNG = 106.7113;
    private static final double BXM_RADIUS_KM = 0.8;

    private final LocationRepository locationRepository;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public void processLocationUpdate(String authenticatedDriverId, LocationUpdateRequest request) {
        double lat = request.getLatitude();
        double lng = request.getLongitude();
        if (!Double.isFinite(lat) || !Double.isFinite(lng) || lat < -90.0 || lat > 90.0 || lng < -180.0 || lng > 180.0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tọa độ GPS không hợp lệ");
        }

        LocationRecord entity = LocationRecord.builder()
                .driverId(authenticatedDriverId)
                .latitude(lat)
                .longitude(lng)
                .timestamp(Instant.now())
                .build();
        locationRepository.save(entity);

        try {
            String message = objectMapper.writeValueAsString(Map.of(
                    "driverId", authenticatedDriverId,
                    "lat", lat,
                    "lng", lng,
                    "timestamp", entity.getTimestamp().toEpochMilli()));
            redisTemplate.convertAndSend(CHANNEL_DRIVER_LOCATION, message);
        } catch (Exception ex) {
            log.error("Failed to publish GPS update to Redis for driverId={}: {}", authenticatedDriverId, ex.getMessage());
        }
    }

    public BigDecimal checkGeofenceSurcharge(double lng, double lat) {
        if (!Double.isFinite(lat) || !Double.isFinite(lng) || lat < -90.0 || lat > 90.0 || lng < -180.0 || lng > 180.0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tọa độ GPS không hợp lệ");
        }
        if (haversineKm(lat, lng, TSN_LAT, TSN_LNG) <= TSN_RADIUS_KM) {
            return new BigDecimal("15000");
        }
        if (haversineKm(lat, lng, BXM_LAT, BXM_LNG) <= BXM_RADIUS_KM) {
            return new BigDecimal("10000");
        }
        return BigDecimal.ZERO;
    }

    private double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double r = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * r * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}

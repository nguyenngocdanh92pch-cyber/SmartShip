package vn.edu.routingservice.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.routingservice.service.RoutingService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Slf4j
@Service
public class RoutingServiceImpl implements RoutingService {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Set<String> ALLOWED_VEHICLES = Set.of("MOTORBIKE", "BIKE", "VAN", "TRUCK", "CAR");
    private static final Pattern COORDINATES_PATTERN = Pattern.compile(
            "^-?\\d+(\\.\\d+)?,-?\\d+(\\.\\d+)?(;-?\\d+(\\.\\d+)?,-?\\d+(\\.\\d+)?){1,11}$");
    private static final long SETTINGS_CACHE_TTL_MS = 60_000L;

    private final RestClient mapboxRestClient;
    private final RestClient shipmentServiceRestClient;
    private final RestClient locationServiceRestClient;
    private final String mapboxAccessToken;

    private volatile Map<String, String> cachedSettings = Collections.emptyMap();
    private volatile long settingsFetchedAtMs = 0L;

    public RoutingServiceImpl(
            @Qualifier("mapboxRestClient") RestClient mapboxRestClient,
            @Qualifier("shipmentServiceRestClient") RestClient shipmentServiceRestClient,
            @Qualifier("locationServiceRestClient") RestClient locationServiceRestClient,
            @Value("${mapbox.access-token:}") String mapboxAccessToken) {
        this.mapboxRestClient = mapboxRestClient;
        this.shipmentServiceRestClient = shipmentServiceRestClient;
        this.locationServiceRestClient = locationServiceRestClient;
        this.mapboxAccessToken = mapboxAccessToken;
    }

    @Override
    public RouteEstimate calculateDistanceAndCost(double originLng, double originLat,
                                                  double destLng, double destLat,
                                                  String vehicleType) {
        validateCoordinatePair(originLng, originLat);
        validateCoordinatePair(destLng, destLat);
        String normalizedVehicle = normalizeAndValidateVehicle(vehicleType);

        JsonNode route = fetchMapboxDirectionsRoute(originLng, originLat, destLng, destLat);
        double distanceKm = route.path("distance").asDouble(0.0) / 1000.0;
        double durationMinutes = route.path("duration").asDouble(0.0) / 60.0;

        BigDecimal finalCost = calculateAdvancedShippingFee(
                distanceKm, normalizedVehicle, originLng, originLat, LocalDateTime.now(VN_ZONE));

        return new RouteEstimate(
                String.format(Locale.US, "%.1f km", distanceKm),
                String.format(Locale.US, "%.0f phút", durationMinutes),
                finalCost,
                distanceKm,
                durationMinutes
        );
    }

    @Override
    public RouteEstimate calculateDistanceForDriver(double originLng, double originLat,
                                                    double destLng, double destLat) {
        validateCoordinatePair(originLng, originLat);
        validateCoordinatePair(destLng, destLat);

        JsonNode route = fetchMapboxDirectionsRoute(originLng, originLat, destLng, destLat);
        double distanceKm = route.path("distance").asDouble(0.0) / 1000.0;
        double durationMinutes = route.path("duration").asDouble(0.0) / 60.0;

        return new RouteEstimate(
                String.format(Locale.US, "%.1f km", distanceKm),
                String.format(Locale.US, "%.0f phút", durationMinutes),
                null,
                distanceKm,
                durationMinutes
        );
    }

    @Override
    public DirectionsRoute optimizeDriverRoute(String coordinates) {
        if (coordinates == null || !COORDINATES_PATTERN.matcher(coordinates.trim()).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Chuỗi tọa độ không hợp lệ (cần từ 2 đến 12 cặp 'lng,lat' cách nhau bằng ';')");
        }
        String sanitized = coordinates.trim();
        for (String pair : sanitized.split(";")) {
            String[] parts = pair.split(",");
            validateCoordinatePair(Double.parseDouble(parts[0]), Double.parseDouble(parts[1]));
        }

        if (mapboxAccessToken == null || mapboxAccessToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Chưa cấu hình dịch vụ bản đồ");
        }

        try {
            JsonNode response = mapboxRestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/optimized-trips/v1/mapbox/driving/{coords}")
                            .queryParam("roundtrip", "true")
                            .queryParam("source", "first")
                            .queryParam("destination", "any")
                            .queryParam("access_token", mapboxAccessToken)
                            .build(sanitized))
                    .retrieve()
                    .body(JsonNode.class);

            if (response != null && "Ok".equals(response.path("code").asText()) && response.has("waypoints")) {
                return new DirectionsRoute("Lộ trình tối ưu", response.get("waypoints").toString());
            }
            log.warn("Mapbox Optimization API returned non-Ok status");
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Không thể tối ưu hóa lộ trình lúc này");
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (Exception ex) {
            // Never log ex.getMessage() directly because it may include the access_token query parameter
            log.error("Mapbox Optimization API call failed: {}", ex.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Dịch vụ tối ưu lộ trình tạm thời gián đoạn");
        }
    }

    public BigDecimal calculateAdvancedShippingFee(double distanceKm, String normalizedVehicle,
                                                   double originLng, double originLat,
                                                   LocalDateTime nowVn) {
        Map<String, String> settings = getPricingSettings();
        BigDecimal baseFare = getDecimal(settings, "base_fare", new BigDecimal("18000"));
        BigDecimal minFare = getDecimal(settings, "min_fare", new BigDecimal("20000"));
        BigDecimal pricePerKm = getDecimal(settings, "price_per_km", new BigDecimal("12000"));

        BigDecimal cost;
        if (distanceKm <= 1.0) {
            cost = baseFare.max(minFare);
        } else {
            BigDecimal extraDistance = BigDecimal.valueOf(distanceKm - 1.0);
            cost = baseFare.add(extraDistance.multiply(pricePerKm)).max(minFare);
        }

        BigDecimal vehicleCoefficient = getDecimal(settings, "vehicle_" + normalizedVehicle.toLowerCase(), BigDecimal.ONE);
        cost = cost.multiply(vehicleCoefficient);

        BigDecimal timeMultiplier = BigDecimal.ONE;
        if (isVietnameseHoliday(nowVn)) {
            BigDecimal holidayPct = getDecimal(settings, "holiday_surcharge", new BigDecimal("20"));
            timeMultiplier = timeMultiplier.add(holidayPct.divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP));
        } else if (isPeakHour(nowVn)) {
            BigDecimal peakPct = getDecimal(settings, "peak_hour_surcharge", new BigDecimal("15"));
            timeMultiplier = timeMultiplier.add(peakPct.divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP));
        }
        cost = cost.multiply(timeMultiplier);

        BigDecimal geofenceSurcharge = fetchGeofenceSurcharge(originLng, originLat);
        cost = cost.add(geofenceSurcharge);

        return cost.setScale(0, RoundingMode.HALF_UP);
    }

    private JsonNode fetchMapboxDirectionsRoute(double originLng, double originLat, double destLng, double destLat) {
        if (mapboxAccessToken == null || mapboxAccessToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Chưa cấu hình dịch vụ bản đồ");
        }
        String coords = String.format(Locale.US, "%f,%f;%f,%f", originLng, originLat, destLng, destLat);
        try {
            JsonNode response = mapboxRestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/directions/v5/mapbox/driving/{coords}")
                            .queryParam("overview", "false")
                            .queryParam("access_token", mapboxAccessToken)
                            .build(coords))
                    .retrieve()
                    .body(JsonNode.class);

            String code = response != null ? response.path("code").asText("") : "";
            if (response != null
                    && "Ok".equals(code)
                    && response.path("routes").isArray()
                    && !response.path("routes").isEmpty()) {
                return response.get("routes").get(0);
            }
            if ("NoRoute".equalsIgnoreCase(code) || "NoSegment".equalsIgnoreCase(code)) {
                log.warn("Mapbox Directions returned {} for coords", code);
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Không tìm thấy tuyến đường giao thông phù hợp giữa hai tọa độ đã chọn");
            }
            log.warn("Mapbox Directions API returned empty routes or non-Ok code={}", code);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Không tìm thấy tuyến đường phù hợp");
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Mapbox Directions API failed: {}", ex.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Không thể kết nối dịch vụ bản đồ. Vui lòng thử lại sau");
        }
    }

    private Map<String, String> getPricingSettings() {
        long nowMs = Instant.now().toEpochMilli();
        if (nowMs - settingsFetchedAtMs < SETTINGS_CACHE_TTL_MS && !cachedSettings.isEmpty()) {
            return cachedSettings;
        }
        try {
            Map<String, String> fetched = shipmentServiceRestClient.get()
                    .uri("/internal/shipments/settings")
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            if (fetched != null) {
                cachedSettings = fetched;
                settingsFetchedAtMs = nowMs;
            }
        } catch (Exception ex) {
            log.warn("Could not refresh pricing settings from shipment-service, using cached/default values");
        }
        return cachedSettings;
    }

    private BigDecimal fetchGeofenceSurcharge(double lng, double lat) {
        try {
            BigDecimal surcharge = locationServiceRestClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/internal/location/geofence-check")
                            .queryParam("lng", String.format(Locale.US, "%f", lng))
                            .queryParam("lat", String.format(Locale.US, "%f", lat))
                            .build())
                    .retrieve()
                    .body(BigDecimal.class);
            return surcharge != null && surcharge.compareTo(BigDecimal.ZERO) >= 0 ? surcharge : BigDecimal.ZERO;
        } catch (Exception ex) {
            log.warn("Geofence check unavailable, defaulting to 0");
            return BigDecimal.ZERO;
        }
    }

    private BigDecimal getDecimal(Map<String, String> settings, String key, BigDecimal fallback) {
        String raw = settings.get(key);
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private String normalizeAndValidateVehicle(String vehicleType) {
        if (vehicleType == null || vehicleType.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Loại phương tiện không được để trống");
        }
        String normalized = vehicleType.trim().toUpperCase();
        if (!ALLOWED_VEHICLES.contains(normalized)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Loại phương tiện không hợp lệ: " + normalized);
        }
        return normalized;
    }

    private void validateCoordinatePair(double lng, double lat) {
        if (!Double.isFinite(lng) || !Double.isFinite(lat) || lng < -180.0 || lng > 180.0 || lat < -90.0 || lat > 90.0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tọa độ GPS không hợp lệ");
        }
    }

    private boolean isPeakHour(LocalDateTime now) {
        int hour = now.getHour();
        return (hour >= 7 && hour < 9) || (hour >= 17 && hour < 19);
    }

    private boolean isVietnameseHoliday(LocalDateTime now) {
        int month = now.getMonthValue();
        int day = now.getDayOfMonth();
        return (month == 1 && day == 1) || (month == 4 && day == 30) || (month == 5 && day == 1) || (month == 9 && day == 2);
    }
}

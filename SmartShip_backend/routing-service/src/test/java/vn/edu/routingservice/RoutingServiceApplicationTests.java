package vn.edu.routingservice;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.routingservice.service.impl.RoutingServiceImpl;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RoutingServiceApplicationTests {

    @Mock private RestClient mapboxRestClient;
    @Mock private RestClient shipmentRestClient;
    @Mock private RestClient locationRestClient;

    private RoutingServiceImpl routingService;

    @BeforeEach
    void setUp() {
        routingService = new RoutingServiceImpl(mapboxRestClient, shipmentRestClient, locationRestClient, "pk.test_token");
    }

    @Test
    void calculateDistanceAndCost_shouldBlockSsrfPathTraversalVehicleType() {
        assertThatThrownBy(() -> routingService.calculateDistanceAndCost(106.7, 10.7, 106.8, 10.8, "../admin/users"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void calculateDistanceAndCost_shouldRejectOutOfRangeCoordinates() {
        assertThatThrownBy(() -> routingService.calculateDistanceAndCost(200.0, 10.7, 106.8, 10.8, "MOTORBIKE"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void optimizeDriverRoute_shouldRejectInjectedOrExcessiveWaypoints() {
        assertThatThrownBy(() -> routingService.optimizeDriverRoute("106.7,10.7;106.8,10.8&evil=1"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.BAD_REQUEST);

        String thirteenCoords = "106.7,10.7;".repeat(12) + "106.8,10.8";
        assertThatThrownBy(() -> routingService.optimizeDriverRoute(thirteenCoords))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void calculateDistanceAndCost_shouldReturn503WhenMapboxFailsInsteadOfZeroCost() {
        when(mapboxRestClient.get()).thenThrow(new RuntimeException("connection timeout"));

        assertThatThrownBy(() -> routingService.calculateDistanceAndCost(106.7, 10.7, 106.8, 10.8, "MOTORBIKE"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void calculateAdvancedShippingFee_shouldBeMonotonicAndRespectMinFarePeakAndHoliday() {
        when(shipmentRestClient.get()).thenThrow(new RuntimeException("offline"));
        when(locationRestClient.get()).thenThrow(new RuntimeException("offline"));

        LocalDateTime offPeak = LocalDateTime.of(2026, 6, 15, 14, 0);
        LocalDateTime peak = LocalDateTime.of(2026, 6, 15, 8, 0);
        LocalDateTime holiday = LocalDateTime.of(2026, 9, 2, 14, 0);

        BigDecimal feeShort = routingService.calculateAdvancedShippingFee(0.5, "MOTORBIKE", 106.7, 10.7, offPeak);
        BigDecimal fee15km = routingService.calculateAdvancedShippingFee(1.5, "MOTORBIKE", 106.7, 10.7, offPeak);
        BigDecimal fee3km = routingService.calculateAdvancedShippingFee(3.0, "MOTORBIKE", 106.7, 10.7, offPeak);
        BigDecimal feePeak = routingService.calculateAdvancedShippingFee(3.0, "MOTORBIKE", 106.7, 10.7, peak);
        BigDecimal feeHoliday = routingService.calculateAdvancedShippingFee(3.0, "MOTORBIKE", 106.7, 10.7, holiday);

        // Short distance must respect minFare (20,000), not drop to 18,000
        assertThat(feeShort).isEqualByComparingTo("20000");
        assertThat(fee15km).isEqualByComparingTo("24000");
        assertThat(fee3km).isEqualByComparingTo("42000");
        assertThat(feePeak).isEqualByComparingTo("48300"); // +15%
        assertThat(feeHoliday).isEqualByComparingTo("50400"); // +20%
    }
}

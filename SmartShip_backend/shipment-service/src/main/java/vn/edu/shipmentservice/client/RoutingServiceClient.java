package vn.edu.shipmentservice.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

@Slf4j
@Component
public class RoutingServiceClient {

    private final RestClient restClient;

    public RoutingServiceClient(@Qualifier("routingServiceRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    public record RouteEstimateDTO(double distanceKm, double durationMinutes, BigDecimal cost) {
    }

    public RouteEstimateDTO getEstimate(double originLng, double originLat,
                                        double destLng, double destLat,
                                        String vehicleType) {
        try {
            RouteEstimateDTO response = restClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/internal/routing/estimate")
                            .queryParam("originLng", originLng)
                            .queryParam("originLat", originLat)
                            .queryParam("destLng", destLng)
                            .queryParam("destLat", destLat)
                            .queryParam("vehicleType", vehicleType)
                            .build())
                    .retrieve()
                    .body(RouteEstimateDTO.class);

            if (response == null || response.cost() == null || response.cost().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Không thể ước tính cước phí vận chuyển lúc này. Vui lòng thử lại sau");
            }
            return response;
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Error calling routing-service: {}", ex.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Dịch vụ tính cước đang bận. Vui lòng thử lại sau");
        }
    }
}

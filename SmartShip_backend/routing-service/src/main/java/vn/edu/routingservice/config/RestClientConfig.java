package vn.edu.routingservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import vn.edu.routingservice.security.GatewayAuthFilter;

import java.time.Duration;

@Configuration
public class RestClientConfig {

    private SimpleClientHttpRequestFactory factory(int connectSec, int readSec) {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(Duration.ofSeconds(connectSec));
        f.setReadTimeout(Duration.ofSeconds(readSec));
        return f;
    }

    @Bean("mapboxRestClient")
    public RestClient mapboxRestClient() {
        return RestClient.builder()
                .baseUrl("https://api.mapbox.com")
                .requestFactory(factory(3, 8))
                .build();
    }

    @Bean("shipmentServiceRestClient")
    public RestClient shipmentServiceRestClient(
            @Value("${services.shipment-service.url:http://localhost:8083}") String shipmentServiceUrl,
            @Value("${security.internal-service-secret}") String internalSecret) {
        return RestClient.builder()
                .baseUrl(shipmentServiceUrl)
                .requestFactory(factory(2, 3))
                .defaultHeader(GatewayAuthFilter.HEADER_INTERNAL_SECRET, internalSecret)
                .build();
    }

    @Bean("locationServiceRestClient")
    public RestClient locationServiceRestClient(
            @Value("${services.location-service.url:http://localhost:8084}") String locationServiceUrl,
            @Value("${security.internal-service-secret}") String internalSecret) {
        return RestClient.builder()
                .baseUrl(locationServiceUrl)
                .requestFactory(factory(2, 3))
                .defaultHeader(GatewayAuthFilter.HEADER_INTERNAL_SECRET, internalSecret)
                .build();
    }
}

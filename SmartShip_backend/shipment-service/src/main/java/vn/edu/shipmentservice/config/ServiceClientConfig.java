package vn.edu.shipmentservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import vn.edu.shipmentservice.security.GatewayAuthFilter;

import java.time.Duration;

@Configuration
public class ServiceClientConfig {

    private SimpleClientHttpRequestFactory requestFactory() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(5));
        return factory;
    }

    @Bean("authServiceRestClient")
    public RestClient authServiceRestClient(
            @Value("${services.auth-service.url:http://localhost:8081}") String authServiceUrl,
            @Value("${security.internal-service-secret}") String internalSecret) {
        return RestClient.builder()
                .baseUrl(authServiceUrl)
                .requestFactory(requestFactory())
                .defaultHeader(GatewayAuthFilter.HEADER_INTERNAL_SECRET, internalSecret)
                .build();
    }

    @Bean("routingServiceRestClient")
    public RestClient routingServiceRestClient(
            @Value("${services.routing-service.url:http://localhost:8086}") String routingServiceUrl,
            @Value("${security.internal-service-secret}") String internalSecret) {
        return RestClient.builder()
                .baseUrl(routingServiceUrl)
                .requestFactory(requestFactory())
                .defaultHeader(GatewayAuthFilter.HEADER_INTERNAL_SECRET, internalSecret)
                .build();
    }
}

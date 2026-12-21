package com.example.notification_service.config;

import com.example.notification_service.security.GatewayAuthFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Configuration
@EnableAsync
public class AppConfig {

    @Bean("userServiceRestClient")
    public RestClient userServiceRestClient(
            @Value("${services.user-service.url:http://localhost:8082}") String userServiceUrl,
            @Value("${security.internal-service-secret}") String internalSecret) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder()
                .baseUrl(userServiceUrl)
                .requestFactory(factory)
                .defaultHeader(GatewayAuthFilter.HEADER_INTERNAL_SECRET, internalSecret)
                .build();
    }
}

package vn.edu.shipmentservice.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import vn.edu.shipmentservice.dto.UserAuthDTO;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Component
public class AuthServiceClient {

    private final RestClient restClient;

    public AuthServiceClient(@Qualifier("authServiceRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    public Map<Long, UserAuthDTO> getUsersBatch(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyMap();
        }
        String idsParam = ids.stream().distinct().map(String::valueOf).collect(Collectors.joining(","));
        try {
            Map<Long, UserAuthDTO> result = restClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/internal/auth/users/batch")
                            .queryParam("ids", idsParam)
                            .build())
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return result != null ? result : Collections.emptyMap();
        } catch (Exception ex) {
            log.warn("Failed to batch-fetch user profiles from auth-service: {}", ex.getMessage());
            return Collections.emptyMap();
        }
    }
}

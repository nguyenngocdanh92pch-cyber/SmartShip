package com.smartship.location_service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartship.location_service.dto.LocationUpdateRequest;
import com.smartship.location_service.entity.LocationRecord;
import com.smartship.location_service.repository.LocationRepository;
import com.smartship.location_service.security.StompJwtAuthChannelInterceptor;
import com.smartship.location_service.service.LocationService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LocationServiceApplicationTests {

    private static final String JWT_SECRET = "TestLocationJwtSecretMustBeAtLeast32BytesLong!";

    @Mock private LocationRepository locationRepository;
    @Mock private StringRedisTemplate redisTemplate;

    private LocationService locationService;
    private StompJwtAuthChannelInterceptor stompInterceptor;

    @BeforeEach
    void setUp() {
        locationService = new LocationService(locationRepository, redisTemplate, new ObjectMapper());
        stompInterceptor = new StompJwtAuthChannelInterceptor(JWT_SECRET);
    }

    @Test
    void processLocationUpdate_shouldSaveAndPublishValidJson() {
        LocationUpdateRequest req = new LocationUpdateRequest();
        req.setLatitude(10.7769);
        req.setLongitude(106.7009);

        locationService.processLocationUpdate("42", req);

        verify(locationRepository).save(any(LocationRecord.class));
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(redisTemplate).convertAndSend(eq(LocationService.CHANNEL_DRIVER_LOCATION), jsonCaptor.capture());
        assertThat(jsonCaptor.getValue()).contains("\"driverId\":\"42\"").contains("10.7769");
    }

    @Test
    void processLocationUpdate_shouldRejectOutOfRangeCoordinates() {
        LocationUpdateRequest bad = new LocationUpdateRequest();
        bad.setLatitude(99.0);
        bad.setLongitude(106.7);

        assertThatThrownBy(() -> locationService.processLocationUpdate("42", bad))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void checkGeofenceSurcharge_shouldDetectAirportAndOutsideZones() {
        assertThat(locationService.checkGeofenceSurcharge(106.6588, 10.8185)).isEqualByComparingTo(new BigDecimal("15000"));
        assertThat(locationService.checkGeofenceSurcharge(106.7113, 10.8143)).isEqualByComparingTo(new BigDecimal("10000"));
        assertThat(locationService.checkGeofenceSurcharge(106.7000, 10.7000)).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void stompInterceptor_shouldRejectUnauthenticatedConnectAndAllowValidJwtAndTopic() {
        StompHeaderAccessor unauthConnect = StompHeaderAccessor.create(StompCommand.CONNECT);
        Message<byte[]> unauthMsg = MessageBuilder.createMessage(new byte[0], unauthConnect.getMessageHeaders());
        assertThatThrownBy(() -> stompInterceptor.preSend(unauthMsg, null))
                .isInstanceOf(MessagingException.class);

        String validJwt = Jwts.builder()
                .setClaims(Map.of("uid", 5L, "role", "SENDER", "type", "ACCESS"))
                .setSubject("0912345678")
                .setExpiration(new Date(System.currentTimeMillis() + 60000))
                .signWith(Keys.hmacShaKeyFor(JWT_SECRET.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS256)
                .compact();

        StompHeaderAccessor authConnect = StompHeaderAccessor.create(StompCommand.CONNECT);
        authConnect.setLeaveMutable(true);
        authConnect.setNativeHeader("Authorization", "Bearer " + validJwt);
        Message<byte[]> authMsg = MessageBuilder.createMessage(new byte[0], authConnect.getMessageHeaders());

        stompInterceptor.preSend(authMsg, null);
        assertThat(authConnect.getUser()).isNotNull();

        StompHeaderAccessor badSub = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        badSub.setUser(authConnect.getUser());
        badSub.setDestination("/topic/admin/secrets");
        assertThatThrownBy(() -> stompInterceptor.preSend(MessageBuilder.createMessage(new byte[0], badSub.getMessageHeaders()), null))
                .isInstanceOf(MessagingException.class);
    }
}

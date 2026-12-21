package com.smartship.authservice;

import com.smartship.authservice.config.FirebaseConfig;
import com.smartship.authservice.service.FirebaseTokenService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class FirebaseTokenServiceTest {

    @Test
    void createCustomToken_shouldReturn503WhenFirebaseIsNotConfigured() {
        FirebaseConfig config = mock(FirebaseConfig.class);
        when(config.isInitialized()).thenReturn(false);

        FirebaseTokenService service = new FirebaseTokenService(config);

        assertThatThrownBy(() -> service.createCustomToken(102L, "SENDER"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode())
                        .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }

    @Test
    void createCustomToken_shouldReturn401WhenUserIdIsNull() {
        FirebaseConfig config = mock(FirebaseConfig.class);
        FirebaseTokenService service = new FirebaseTokenService(config);

        assertThatThrownBy(() -> service.createCustomToken(null, "SENDER"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode())
                        .isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void createCustomToken_shouldMintWithNumericUidAndNormalizedClaims() {
        FirebaseConfig config = mock(FirebaseConfig.class);
        when(config.isInitialized()).thenReturn(true);

        AtomicReference<String> capturedUid = new AtomicReference<>();
        AtomicReference<Map<String, Object>> capturedClaims = new AtomicReference<>();

        FirebaseTokenService service = new FirebaseTokenService(config) {
            @Override
            protected String mintToken(String uid, Map<String, Object> claims) {
                capturedUid.set(uid);
                capturedClaims.set(claims);
                return "firebase-custom-jwt-token";
            }
        };

        String token = service.createCustomToken(205L, "driver");

        assertThat(token).isEqualTo("firebase-custom-jwt-token");
        assertThat(capturedUid.get()).isEqualTo("205");
        assertThat(capturedClaims.get())
                .containsEntry("role", "DRIVER")
                .containsEntry("userId", 205L);
    }
}

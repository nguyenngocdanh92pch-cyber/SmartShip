package com.smartship.authservice;

import com.smartship.authservice.util.JwtUtil;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class JwtUtilTest {

    private static final String VALID_SECRET = "TestSecretKeyMustBeAtLeast32BytesLongForHS256!";

    @Test
    void constructor_shouldRejectShortSecret() {
        assertThatThrownBy(() -> new JwtUtil("short-secret", 60000, 120000))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }

    @Test
    void generateAccessToken_shouldIncludeUidRoleTypeAndJti() {
        JwtUtil jwtUtil = new JwtUtil(VALID_SECRET, 60000, 120000);
        String token = jwtUtil.generateAccessToken(42L, "0912345678", "DRIVER");

        assertThat(jwtUtil.isTokenValid(token)).isTrue();
        Claims claims = jwtUtil.parseClaims(token);
        assertThat(claims.getSubject()).isEqualTo("0912345678");
        assertThat(jwtUtil.extractUserId(claims)).isEqualTo(42L);
        assertThat(jwtUtil.extractRole(claims)).isEqualTo("DRIVER");
        assertThat(jwtUtil.extractTokenType(claims)).isEqualTo("ACCESS");
        assertThat(claims.getId()).isNotBlank();
    }

    @Test
    void generateRefreshToken_shouldHaveRefreshType() {
        JwtUtil jwtUtil = new JwtUtil(VALID_SECRET, 60000, 120000);
        String refresh = jwtUtil.generateRefreshToken(7L, "0987654321", "SENDER");

        Claims claims = jwtUtil.parseClaims(refresh);
        assertThat(jwtUtil.extractTokenType(claims)).isEqualTo("REFRESH");
        assertThat(jwtUtil.extractUserId(claims)).isEqualTo(7L);
    }

    @Test
    void isTokenValid_shouldReturnFalseForExpiredOrTamperedToken() {
        JwtUtil expiredUtil = new JwtUtil(VALID_SECRET, -1000, -1000);
        String expired = expiredUtil.generateAccessToken(1L, "0900000001", "SENDER");
        assertThat(expiredUtil.isTokenValid(expired)).isFalse();

        JwtUtil otherSecretUtil = new JwtUtil("AnotherDifferentSecretKeyAtLeast32BytesLong!!", 60000, 120000);
        String validForSelf = new JwtUtil(VALID_SECRET, 60000, 120000).generateAccessToken(1L, "0900000001", "ADMIN");
        assertThat(otherSecretUtil.isTokenValid(validForSelf)).isFalse();
    }
}

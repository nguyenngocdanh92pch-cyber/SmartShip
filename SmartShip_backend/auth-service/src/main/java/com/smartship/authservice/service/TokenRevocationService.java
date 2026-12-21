package com.smartship.authservice.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Slf4j
@Service
public class TokenRevocationService {

    private static final String BLACKLIST_PREFIX = "auth:blacklist:";
    private static final String REFRESH_PREFIX = "auth:refresh:";
    private static final String INVALID_BEFORE_PREFIX = "auth:invalid_before:";

    private final StringRedisTemplate redisTemplate;

    public TokenRevocationService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public void storeRefreshToken(String jti, Long userId, long ttlMs) {
        try {
            redisTemplate.opsForValue().set(REFRESH_PREFIX + jti, String.valueOf(userId), Duration.ofMillis(ttlMs));
        } catch (Exception ex) {
            log.error("Failed to persist refresh token in Redis for userId={}", userId, ex);
        }
    }

    public boolean isRefreshTokenActive(String jti, Long userId) {
        try {
            String storedUserId = redisTemplate.opsForValue().get(REFRESH_PREFIX + jti);
            return storedUserId != null && storedUserId.equals(String.valueOf(userId));
        } catch (Exception ex) {
            log.error("Failed to verify refresh token in Redis", ex);
            return false;
        }
    }

    public void revokeRefreshToken(String jti) {
        if (jti == null || jti.isBlank()) {
            return;
        }
        try {
            redisTemplate.delete(REFRESH_PREFIX + jti);
        } catch (Exception ex) {
            log.error("Failed to revoke refresh token jti={}", jti, ex);
        }
    }

    public void blacklistAccessToken(String jti, long remainingTtlMs) {
        if (jti == null || jti.isBlank() || remainingTtlMs <= 0) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(BLACKLIST_PREFIX + jti, "1", Duration.ofMillis(remainingTtlMs));
        } catch (Exception ex) {
            log.error("Failed to blacklist access token jti={}", jti, ex);
        }
    }

    public void invalidateAllUserTokens(Long userId, long refreshTtlMs) {
        try {
            redisTemplate.opsForValue().set(
                    INVALID_BEFORE_PREFIX + userId,
                    String.valueOf(System.currentTimeMillis()),
                    Duration.ofMillis(refreshTtlMs));
        } catch (Exception ex) {
            log.error("Failed to invalidate all tokens for userId={}", userId, ex);
        }
    }
}

package vn.edu.apigateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

@Slf4j
@Component
public class JwtAuthAndRbacGlobalFilter implements GlobalFilter, Ordered {

    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_USER_ROLE = "X-User-Role";
    public static final String HEADER_USER_PHONE = "X-User-Phone";
    public static final String HEADER_TOKEN_JTI = "X-Token-Jti";
    public static final String HEADER_GATEWAY_SIGNATURE = "X-Gateway-Signature";
    public static final String HEADER_INTERNAL_SECRET = "X-Internal-Secret";
    public static final String HEADER_CORRELATION_ID = "X-Correlation-Id";

    private static final String BLACKLIST_PREFIX = "auth:blacklist:";
    private static final String INVALID_BEFORE_PREFIX = "auth:invalid_before:";

    private final JwtValidator jwtValidator;
    private final RbacRuleRegistry rbacRuleRegistry;
    private final ReactiveStringRedisTemplate redisTemplate;

    public JwtAuthAndRbacGlobalFilter(
            JwtValidator jwtValidator,
            RbacRuleRegistry rbacRuleRegistry,
            ObjectProvider<ReactiveStringRedisTemplate> redisTemplateProvider) {
        this.jwtValidator = jwtValidator;
        this.rbacRuleRegistry = rbacRuleRegistry;
        this.redisTemplate = redisTemplateProvider.getIfAvailable();
    }

    @Override
    public int getOrder() {
        return -100;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        HttpMethod method = request.getMethod();
        String path = request.getURI().getPath();

        if (HttpMethod.OPTIONS.equals(method)) {
            return chain.filter(exchange);
        }

        String correlationId = request.getHeaders().getFirst(HEADER_CORRELATION_ID);
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }
        final String finalCorrelationId = correlationId;

        RbacRuleRegistry.RouteRule rule = rbacRuleRegistry.match(method, path);

        if (rule.accessType() == RbacRuleRegistry.AccessType.BLOCKED) {
            return writeError(exchange, HttpStatus.FORBIDDEN, "FORBIDDEN", "Access to internal endpoints is forbidden");
        }

        if (rule.accessType() == RbacRuleRegistry.AccessType.PUBLIC) {
            String publicSig = jwtValidator.computeGatewaySignature("PUBLIC");
            ServerHttpRequest mutated = sanitizeHeaders(request.mutate())
                    .header(HEADER_GATEWAY_SIGNATURE, publicSig)
                    .header(HEADER_CORRELATION_ID, finalCorrelationId)
                    .build();
            return chain.filter(exchange.mutate().request(mutated).build());
        }

        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return writeError(exchange, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Missing or malformed Authorization header");
        }

        String token = authHeader.substring(7).trim();
        Claims claims;
        try {
            claims = jwtValidator.validateAccessToken(token);
        } catch (JwtException | IllegalArgumentException ex) {
            log.debug("JWT validation failed for path {}: {}", path, ex.getMessage());
            return writeError(exchange, HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "Token không hợp lệ hoặc đã hết hạn");
        }

        Object uidObj = claims.get("uid");
        String role = claims.get("role", String.class);
        String phone = claims.getSubject();
        String jti = claims.getId();
        long issuedAtMs = claims.getIssuedAt() != null ? claims.getIssuedAt().getTime() : 0L;

        if (uidObj == null || role == null || role.isBlank()) {
            return writeError(exchange, HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "Token thiếu thông tin định danh");
        }

        String userId = String.valueOf(uidObj);
        String normalizedRole = role.toUpperCase();

        return isTokenRevoked(jti, userId, issuedAtMs)
                .flatMap(revoked -> {
                    if (revoked) {
                        return writeError(exchange, HttpStatus.UNAUTHORIZED, "TOKEN_REVOKED", "Phiên đăng nhập đã hết hiệu lực");
                    }
                    if (!rule.allowedRoles().contains(normalizedRole)) {
                        log.warn("RBAC denied: userId={} role={} method={} path={}", userId, normalizedRole, method, path);
                        return writeError(exchange, HttpStatus.FORBIDDEN, "FORBIDDEN", "Bạn không có quyền truy cập tài nguyên này");
                    }

                    String sigPayload = userId + ":" + normalizedRole + ":" + (phone != null ? phone : "");
                    String signature = jwtValidator.computeGatewaySignature(sigPayload);

                    ServerHttpRequest mutated = sanitizeHeaders(request.mutate())
                            .header(HEADER_USER_ID, userId)
                            .header(HEADER_USER_ROLE, normalizedRole)
                            .header(HEADER_USER_PHONE, phone != null ? phone : "")
                            .header(HEADER_TOKEN_JTI, jti != null ? jti : "")
                            .header(HEADER_GATEWAY_SIGNATURE, signature)
                            .header(HEADER_CORRELATION_ID, finalCorrelationId)
                            .build();

                    return chain.filter(exchange.mutate().request(mutated).build());
                });
    }

    private Mono<Boolean> isTokenRevoked(String jti, String userId, long issuedAtMs) {
        if (redisTemplate == null) {
            return Mono.just(false);
        }
        Mono<Boolean> jtiBlacklisted = (jti == null || jti.isBlank())
                ? Mono.just(false)
                : redisTemplate.hasKey(BLACKLIST_PREFIX + jti)
                        .onErrorResume(ex -> {
                            log.warn("Redis unavailable during blacklist check: {}", ex.getMessage());
                            return Mono.just(false);
                        });

        Mono<Boolean> invalidatedBefore = redisTemplate.opsForValue().get(INVALID_BEFORE_PREFIX + userId)
                .map(ts -> {
                    try {
                        return issuedAtMs < Long.parseLong(ts);
                    } catch (NumberFormatException e) {
                        return false;
                    }
                })
                .defaultIfEmpty(false)
                .onErrorResume(ex -> {
                    log.warn("Redis unavailable during invalid_before check: {}", ex.getMessage());
                    return Mono.just(false);
                });

        return Mono.zip(jtiBlacklisted, invalidatedBefore)
                .map(tuple -> tuple.getT1() || tuple.getT2());
    }

    private ServerHttpRequest.Builder sanitizeHeaders(ServerHttpRequest.Builder builder) {
        return builder.headers(headers -> {
            headers.remove(HEADER_USER_ID);
            headers.remove(HEADER_USER_ROLE);
            headers.remove(HEADER_USER_PHONE);
            headers.remove(HEADER_TOKEN_JTI);
            headers.remove(HEADER_GATEWAY_SIGNATURE);
            headers.remove(HEADER_INTERNAL_SECRET);
        });
    }

    private Mono<Void> writeError(ServerWebExchange exchange, HttpStatus status, String error, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = String.format(
                "{\"timestamp\":\"%s\",\"status\":%d,\"error\":\"%s\",\"message\":\"%s\"}",
                Instant.now(), status.value(), error, message.replace("\"", "\\\""));
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }
}

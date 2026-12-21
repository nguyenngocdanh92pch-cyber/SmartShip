package vn.edu.apigateway.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

@Slf4j
@Component
public class RateLimitGlobalFilter implements GlobalFilter, Ordered {

    private static final Duration WINDOW = Duration.ofMinutes(1);
    private final ReactiveStringRedisTemplate redisTemplate;

    public RateLimitGlobalFilter(ObjectProvider<ReactiveStringRedisTemplate> redisTemplateProvider) {
        this.redisTemplate = redisTemplateProvider.getIfAvailable();
    }

    @Override
    public int getOrder() {
        return -150;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (redisTemplate == null) {
            return chain.filter(exchange);
        }

        String path = exchange.getRequest().getURI().getPath();
        int limit = resolveLimitPerMinute(path);
        if (limit <= 0) {
            return chain.filter(exchange);
        }

        String clientIp = extractClientIp(exchange);
        String bucket = path.startsWith("/auth/") ? "auth"
                : path.startsWith("/chatbot/") ? "chatbot"
                : path.startsWith("/routing/") ? "routing"
                : "upload";
        String key = "rl:" + bucket + ":" + clientIp;

        return redisTemplate.opsForValue().increment(key)
                .flatMap(count -> {
                    if (count != null && count == 1L) {
                        return redisTemplate.expire(key, WINDOW).thenReturn(count);
                    }
                    return Mono.just(count != null ? count : 0L);
                })
                .onErrorResume(ex -> {
                    log.debug("Redis unavailable for rate-limiting: {}", ex.getMessage());
                    return Mono.just(0L);
                })
                .flatMap(count -> {
                    if (count > limit) {
                        ServerHttpResponse response = exchange.getResponse();
                        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
                        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
                        String body = String.format(
                                "{\"timestamp\":\"%s\",\"status\":429,\"error\":\"TOO_MANY_REQUESTS\",\"message\":\"Quá nhiều yêu cầu. Vui lòng thử lại sau 1 phút\"}",
                                Instant.now());
                        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
                        return response.writeWith(Mono.just(buffer));
                    }
                    return chain.filter(exchange);
                });
    }

    private int resolveLimitPerMinute(String path) {
        if ("/auth/login".equals(path) || "/auth/register".equals(path)) {
            return 20;
        }
        if ("/chatbot/ask".equals(path)) {
            return 30;
        }
        if (path.startsWith("/routing/")) {
            return 60;
        }
        if (path.endsWith("/upload-image")) {
            return 20;
        }
        return 0;
    }

    private String extractClientIp(ServerWebExchange exchange) {
        String forwarded = exchange.getRequest().getHeaders().getFirst("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        InetSocketAddress remote = exchange.getRequest().getRemoteAddress();
        return remote != null && remote.getAddress() != null ? remote.getAddress().getHostAddress() : "unknown";
    }
}

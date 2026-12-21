package vn.edu.apigateway;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import vn.edu.apigateway.security.JwtAuthAndRbacGlobalFilter;
import vn.edu.apigateway.security.JwtValidator;
import vn.edu.apigateway.security.RbacRuleRegistry;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class JwtAuthAndRbacGlobalFilterTest {

    private static final String JWT_SECRET = "TestGatewayJwtSecretMustBeAtLeast32BytesLong!!";
    private static final String GW_SECRET = "TestGatewaySharedSecretMustBeAtLeast32Bytes!!";

    private JwtValidator jwtValidator;
    private JwtAuthAndRbacGlobalFilter filter;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        jwtValidator = new JwtValidator(JWT_SECRET, GW_SECRET);
        ObjectProvider<ReactiveStringRedisTemplate> emptyRedis = mock(ObjectProvider.class);
        when(emptyRedis.getIfAvailable()).thenReturn(null);
        filter = new JwtAuthAndRbacGlobalFilter(jwtValidator, new RbacRuleRegistry(), emptyRedis);
    }

    private String mintToken(Long uid, String role, String type) {
        return Jwts.builder()
                .setClaims(Map.of("uid", uid, "role", role, "type", type))
                .setId(UUID.randomUUID().toString())
                .setSubject("0912345678")
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 60000))
                .signWith(Keys.hmacShaKeyFor(JWT_SECRET.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS256)
                .compact();
    }

    @Test
    void filter_shouldRejectMissingTokenOnProtectedRoute() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/users/me").build());
        GatewayFilterChain chain = mock(GatewayFilterChain.class);

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verifyNoInteractions(chain);
    }

    @Test
    void filter_shouldBlockInternalRoutesEvenWithAdminToken() {
        String adminToken = mintToken(1L, "ADMIN", "ACCESS");
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/internal/auth/users/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .build());
        GatewayFilterChain chain = mock(GatewayFilterChain.class);

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verifyNoInteractions(chain);
    }

    @Test
    void filter_shouldReturn403WhenSenderCallsAdminEndpoint() {
        String senderToken = mintToken(10L, "SENDER", "ACCESS");
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/chatbot/knowledge")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + senderToken)
                        .build());
        GatewayFilterChain chain = mock(GatewayFilterChain.class);

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verifyNoInteractions(chain);
    }

    @Test
    void filter_shouldStripSpoofedHeadersAndInjectSignedHeadersForValidDriver() {
        String driverToken = mintToken(77L, "DRIVER", "ACCESS");
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/location/update")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + driverToken)
                        .header(JwtAuthAndRbacGlobalFilter.HEADER_USER_ROLE, "ADMIN")
                        .header(JwtAuthAndRbacGlobalFilter.HEADER_USER_ID, "1")
                        .header(JwtAuthAndRbacGlobalFilter.HEADER_INTERNAL_SECRET, "spoofed")
                        .build());

        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            forwarded.set(ex);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertThat(forwarded.get()).isNotNull();
        HttpHeaders out = forwarded.get().getRequest().getHeaders();
        assertThat(out.getFirst(JwtAuthAndRbacGlobalFilter.HEADER_USER_ID)).isEqualTo("77");
        assertThat(out.getFirst(JwtAuthAndRbacGlobalFilter.HEADER_USER_ROLE)).isEqualTo("DRIVER");
        assertThat(out.getFirst(JwtAuthAndRbacGlobalFilter.HEADER_INTERNAL_SECRET)).isNull();
        assertThat(out.getFirst(JwtAuthAndRbacGlobalFilter.HEADER_GATEWAY_SIGNATURE))
                .isEqualTo(jwtValidator.computeGatewaySignature("77:DRIVER:0912345678"));
    }

    @Test
    void filter_shouldRejectRefreshTokenUsedAsAccessToken() {
        String refreshToken = mintToken(10L, "SENDER", "REFRESH");
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + refreshToken)
                        .build());
        GatewayFilterChain chain = mock(GatewayFilterChain.class);

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verifyNoInteractions(chain);
    }

    @Test
    void filter_shouldAllowAuthenticatedUsersForFirebaseTokenAndBlockAnonymous() {
        MockServerWebExchange anonExchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/auth/firebase-token").build());
        GatewayFilterChain blockedChain = mock(GatewayFilterChain.class);
        filter.filter(anonExchange, blockedChain).block();
        assertThat(anonExchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verifyNoInteractions(blockedChain);

        String senderToken = mintToken(102L, "SENDER", "ACCESS");
        MockServerWebExchange senderExchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/auth/firebase-token")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + senderToken)
                        .build());
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        filter.filter(senderExchange, ex -> {
            forwarded.set(ex);
            return Mono.empty();
        }).block();
        assertThat(forwarded.get()).isNotNull();
        assertThat(forwarded.get().getRequest().getHeaders().getFirst(JwtAuthAndRbacGlobalFilter.HEADER_USER_ID))
                .isEqualTo("102");
    }

    @Test
    void filter_shouldEnforceDriverRoleOnKycAndAdminRoleOnDriverReject() {
        String senderToken = mintToken(102L, "SENDER", "ACCESS");
        MockServerWebExchange senderKyc = MockServerWebExchange.from(
                MockServerHttpRequest.put("/users/me/kyc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + senderToken)
                        .build());
        GatewayFilterChain blockedChain = mock(GatewayFilterChain.class);
        filter.filter(senderKyc, blockedChain).block();
        assertThat(senderKyc.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        String driverToken = mintToken(77L, "DRIVER", "ACCESS");
        MockServerWebExchange driverReject = MockServerWebExchange.from(
                MockServerHttpRequest.put("/users/admin/drivers/88/reject")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + driverToken)
                        .build());
        filter.filter(driverReject, blockedChain).block();
        assertThat(driverReject.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verifyNoInteractions(blockedChain);
    }
}

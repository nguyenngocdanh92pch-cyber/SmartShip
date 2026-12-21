package com.smartship.authservice.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.List;

@Slf4j
@Component
public class GatewayAuthFilter extends OncePerRequestFilter {

    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_USER_ROLE = "X-User-Role";
    public static final String HEADER_USER_PHONE = "X-User-Phone";
    public static final String HEADER_TOKEN_JTI = "X-Token-Jti";
    public static final String HEADER_GATEWAY_SIGNATURE = "X-Gateway-Signature";
    public static final String HEADER_INTERNAL_SECRET = "X-Internal-Secret";

    private final String gatewaySharedSecret;
    private final String internalServiceSecret;
    private final boolean enforceGatewaySignature;

    public GatewayAuthFilter(
            @Value("${security.gateway-shared-secret}") String gatewaySharedSecret,
            @Value("${security.internal-service-secret}") String internalServiceSecret,
            @Value("${security.enforce-gateway-signature:true}") boolean enforceGatewaySignature) {
        this.gatewaySharedSecret = gatewaySharedSecret;
        this.internalServiceSecret = internalServiceSecret;
        this.enforceGatewaySignature = enforceGatewaySignature;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();

        if (path.startsWith("/actuator/health")) {
            filterChain.doFilter(request, response);
            return;
        }

        if (path.startsWith("/internal/")) {
            String providedInternal = request.getHeader(HEADER_INTERNAL_SECRET);
            if (providedInternal != null && constantTimeEquals(providedInternal, internalServiceSecret)) {
                UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                        new SmartShipPrincipal(0L, "internal", "INTERNAL", null),
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_INTERNAL")));
                SecurityContextHolder.getContext().setAuthentication(auth);
                filterChain.doFilter(request, response);
                return;
            }
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Forbidden internal endpoint");
            return;
        }

        String userIdHeader = request.getHeader(HEADER_USER_ID);
        String roleHeader = request.getHeader(HEADER_USER_ROLE);
        String phoneHeader = request.getHeader(HEADER_USER_PHONE);
        String jtiHeader = request.getHeader(HEADER_TOKEN_JTI);
        String signatureHeader = request.getHeader(HEADER_GATEWAY_SIGNATURE);

        if (userIdHeader != null && roleHeader != null) {
            String payload = userIdHeader + ":" + roleHeader + ":" + (phoneHeader != null ? phoneHeader : "");
            if (verifySignature(payload, signatureHeader)) {
                try {
                    Long userId = Long.parseLong(userIdHeader);
                    SmartShipPrincipal principal = new SmartShipPrincipal(userId, phoneHeader, roleHeader, jtiHeader);
                    UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                            principal,
                            null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + roleHeader.toUpperCase())));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                } catch (NumberFormatException ex) {
                    log.warn("Invalid X-User-Id header received");
                    response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid user identity");
                    return;
                }
            } else {
                log.warn("Rejected spoofed identity headers for path {}", path);
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Invalid gateway signature");
                return;
            }
        } else if (enforceGatewaySignature) {
            if (!verifySignature("PUBLIC", signatureHeader)) {
                log.warn("Direct unproxied access blocked for path {}", path);
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Direct access not allowed; use API Gateway");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private boolean verifySignature(String payload, String providedSignature) {
        if (providedSignature == null || providedSignature.isBlank()) {
            return false;
        }
        String expected = computeHmac(payload, gatewaySharedSecret);
        return constantTimeEquals(expected, providedSignature);
    }

    public static String computeHmac(String data, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec secretKeySpec = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(secretKeySpec);
            byte[] raw = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(raw);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to compute gateway HMAC", e);
        }
    }

    private boolean constantTimeEquals(String a, String b) {
        return MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8),
                b.getBytes(StandardCharsets.UTF_8));
    }
}

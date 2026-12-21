package vn.edu.chatbotservice.security;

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
    public static final String HEADER_GATEWAY_SIGNATURE = "X-Gateway-Signature";

    private final String gatewaySharedSecret;
    private final boolean enforceGatewaySignature;

    public GatewayAuthFilter(
            @Value("${security.gateway-shared-secret}") String gatewaySharedSecret,
            @Value("${security.enforce-gateway-signature:true}") boolean enforceGatewaySignature) {
        this.gatewaySharedSecret = gatewaySharedSecret;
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

        String userIdHeader = request.getHeader(HEADER_USER_ID);
        String roleHeader = request.getHeader(HEADER_USER_ROLE);
        String phoneHeader = request.getHeader(HEADER_USER_PHONE);
        String signatureHeader = request.getHeader(HEADER_GATEWAY_SIGNATURE);

        if (userIdHeader != null && roleHeader != null) {
            String payload = userIdHeader + ":" + roleHeader + ":" + (phoneHeader != null ? phoneHeader : "");
            if (verifySignature(payload, signatureHeader)) {
                try {
                    Long userId = Long.parseLong(userIdHeader);
                    UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                            new SmartShipPrincipal(userId, phoneHeader, roleHeader),
                            null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + roleHeader.toUpperCase())));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                } catch (NumberFormatException ex) {
                    response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid user identity");
                    return;
                }
            } else {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Invalid gateway signature");
                return;
            }
        } else if (enforceGatewaySignature) {
            if (!verifySignature("PUBLIC", signatureHeader)) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Direct access blocked; use API Gateway");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private boolean verifySignature(String payload, String providedSignature) {
        if (providedSignature == null || providedSignature.isBlank()) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(gatewaySharedSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String expected = Base64.getEncoder().encodeToString(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
            return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), providedSignature.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            return false;
        }
    }
}

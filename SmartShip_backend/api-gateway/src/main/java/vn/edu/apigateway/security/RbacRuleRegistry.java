package vn.edu.apigateway.security;

import org.springframework.http.HttpMethod;
import org.springframework.http.server.PathContainer;
import org.springframework.stereotype.Component;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import java.util.List;
import java.util.Set;

@Component
public class RbacRuleRegistry {

    private static final Set<String> ALL_ROLES = Set.of("SENDER", "DRIVER", "ADMIN");
    private static final Set<String> ADMIN_ONLY = Set.of("ADMIN");
    private static final Set<String> DRIVER_ONLY = Set.of("DRIVER");
    private static final Set<String> DRIVER_OR_ADMIN = Set.of("DRIVER", "ADMIN");
    private static final Set<String> SENDER_ONLY = Set.of("SENDER");
    private static final Set<String> SENDER_OR_ADMIN = Set.of("SENDER", "ADMIN");

    public record RouteRule(HttpMethod method, PathPattern pattern, AccessType accessType, Set<String> allowedRoles) {
    }

    public enum AccessType {
        BLOCKED, PUBLIC, ROLE_REQUIRED
    }

    private final List<RouteRule> rules;

    public RbacRuleRegistry() {
        PathPatternParser parser = new PathPatternParser();
        this.rules = List.of(
                // 1. Block all internal service-to-service endpoints at Gateway
                rule(parser, null, "/internal/**", AccessType.BLOCKED, Set.of()),

                // 2. Public endpoints
                rule(parser, HttpMethod.GET, "/actuator/health/**", AccessType.PUBLIC, Set.of()),
                rule(parser, HttpMethod.GET, "/actuator/health", AccessType.PUBLIC, Set.of()),
                rule(parser, HttpMethod.GET, "/swagger-ui.html", AccessType.PUBLIC, Set.of()),
                rule(parser, HttpMethod.GET, "/swagger-ui/**", AccessType.PUBLIC, Set.of()),
                rule(parser, HttpMethod.GET, "/webjars/swagger-ui/**", AccessType.PUBLIC, Set.of()),
                rule(parser, HttpMethod.GET, "/v3/api-docs", AccessType.PUBLIC, Set.of()),
                rule(parser, HttpMethod.GET, "/v3/api-docs/**", AccessType.PUBLIC, Set.of()),
                rule(parser, HttpMethod.POST, "/auth/login", AccessType.PUBLIC, Set.of()),
                rule(parser, HttpMethod.POST, "/auth/register", AccessType.PUBLIC, Set.of()),
                rule(parser, HttpMethod.POST, "/auth/refresh", AccessType.PUBLIC, Set.of()),
                rule(parser, HttpMethod.GET, "/shipments/payments/vnpay-return", AccessType.PUBLIC, Set.of()),
                rule(parser, HttpMethod.POST, "/shipments/payments/vnpay-ipn", AccessType.PUBLIC, Set.of()),
                // WebSocket handshake: authenticated at STOMP CONNECT by location-service
                rule(parser, HttpMethod.GET, "/ws-location/**", AccessType.PUBLIC, Set.of()),

                // 3. Auth-service protected endpoints
                rule(parser, HttpMethod.GET, "/auth/admin/**", AccessType.ROLE_REQUIRED, ADMIN_ONLY),
                rule(parser, null, "/auth/me/**", AccessType.ROLE_REQUIRED, ALL_ROLES),
                rule(parser, HttpMethod.POST, "/auth/logout", AccessType.ROLE_REQUIRED, ALL_ROLES),
                rule(parser, HttpMethod.POST, "/auth/firebase-token", AccessType.ROLE_REQUIRED, ALL_ROLES),

                // 4. User-service endpoints
                rule(parser, HttpMethod.GET, "/users/me", AccessType.ROLE_REQUIRED, ALL_ROLES),
                rule(parser, HttpMethod.PUT, "/users/me", AccessType.ROLE_REQUIRED, ALL_ROLES),
                rule(parser, HttpMethod.PUT, "/users/me/kyc", AccessType.ROLE_REQUIRED, DRIVER_ONLY),
                rule(parser, HttpMethod.POST, "/users/upload-image", AccessType.ROLE_REQUIRED, ALL_ROLES),
                rule(parser, HttpMethod.GET, "/users/customers", AccessType.ROLE_REQUIRED, ADMIN_ONLY),
                rule(parser, HttpMethod.GET, "/users/drivers", AccessType.ROLE_REQUIRED, ADMIN_ONLY),
                rule(parser, HttpMethod.GET, "/users/dashboard-stats", AccessType.ROLE_REQUIRED, ADMIN_ONLY),
                rule(parser, null, "/users/admin/**", AccessType.ROLE_REQUIRED, ADMIN_ONLY),

                // 5. Shipment-service endpoints (specific paths before wildcard /{id})
                rule(parser, HttpMethod.POST, "/shipments/payments/create-url", AccessType.ROLE_REQUIRED, SENDER_ONLY),
                rule(parser, HttpMethod.GET, "/shipments/vouchers/validate/**", AccessType.ROLE_REQUIRED, SENDER_OR_ADMIN),
                rule(parser, HttpMethod.GET, "/shipments/vouchers/available", AccessType.ROLE_REQUIRED, SENDER_OR_ADMIN),
                rule(parser, null, "/shipments/vouchers/**", AccessType.ROLE_REQUIRED, ADMIN_ONLY),
                rule(parser, null, "/shipments/vouchers", AccessType.ROLE_REQUIRED, ADMIN_ONLY),
                rule(parser, null, "/shipments/settings/**", AccessType.ROLE_REQUIRED, ADMIN_ONLY),
                rule(parser, null, "/shipments/settings", AccessType.ROLE_REQUIRED, ADMIN_ONLY),
                rule(parser, HttpMethod.POST, "/shipments/upload-image", AccessType.ROLE_REQUIRED, ALL_ROLES),
                rule(parser, HttpMethod.GET, "/shipments/history", AccessType.ROLE_REQUIRED, SENDER_ONLY),
                rule(parser, HttpMethod.GET, "/shipments/sender/**", AccessType.ROLE_REQUIRED, SENDER_OR_ADMIN),
                rule(parser, HttpMethod.GET, "/shipments/available", AccessType.ROLE_REQUIRED, DRIVER_OR_ADMIN),
                rule(parser, HttpMethod.POST, "/shipments/{id}/accept", AccessType.ROLE_REQUIRED, DRIVER_ONLY),
                rule(parser, HttpMethod.POST, "/shipments/{id}/arrived-pickup", AccessType.ROLE_REQUIRED, DRIVER_ONLY),
                rule(parser, HttpMethod.PUT, "/shipments/{id}/status", AccessType.ROLE_REQUIRED, DRIVER_OR_ADMIN),
                rule(parser, HttpMethod.POST, "/shipments/{id}/rate", AccessType.ROLE_REQUIRED, SENDER_ONLY),
                rule(parser, HttpMethod.GET, "/shipments/driver/**", AccessType.ROLE_REQUIRED, DRIVER_OR_ADMIN),
                rule(parser, HttpMethod.GET, "/shipments/earnings/**", AccessType.ROLE_REQUIRED, DRIVER_OR_ADMIN),
                rule(parser, null, "/shipments/wallet/**", AccessType.ROLE_REQUIRED, DRIVER_ONLY),
                rule(parser, HttpMethod.GET, "/shipments/list", AccessType.ROLE_REQUIRED, ADMIN_ONLY),
                rule(parser, null, "/shipments/admin/**", AccessType.ROLE_REQUIRED, ADMIN_ONLY),
                rule(parser, HttpMethod.GET, "/shipments/analytics", AccessType.ROLE_REQUIRED, ADMIN_ONLY),
                rule(parser, HttpMethod.GET, "/shipments/live", AccessType.ROLE_REQUIRED, ADMIN_ONLY),
                rule(parser, HttpMethod.PUT, "/shipments/republish/**", AccessType.ROLE_REQUIRED, ADMIN_ONLY),
                rule(parser, HttpMethod.PUT, "/shipments/republish-all", AccessType.ROLE_REQUIRED, ADMIN_ONLY),
                rule(parser, HttpMethod.PUT, "/shipments/cancel/{id}", AccessType.ROLE_REQUIRED, ALL_ROLES),
                rule(parser, HttpMethod.POST, "/shipments/", AccessType.ROLE_REQUIRED, SENDER_ONLY),
                rule(parser, HttpMethod.POST, "/shipments", AccessType.ROLE_REQUIRED, SENDER_ONLY),
                rule(parser, HttpMethod.GET, "/shipments/{id}", AccessType.ROLE_REQUIRED, ALL_ROLES),

                // 6. Routing-service endpoints
                rule(parser, HttpMethod.GET, "/routing/estimate", AccessType.ROLE_REQUIRED, SENDER_OR_ADMIN),
                rule(parser, HttpMethod.GET, "/routing/driver/estimate", AccessType.ROLE_REQUIRED, DRIVER_OR_ADMIN),
                rule(parser, HttpMethod.GET, "/routing/optimize", AccessType.ROLE_REQUIRED, DRIVER_OR_ADMIN),

                // 7. Location-service endpoints
                rule(parser, HttpMethod.POST, "/location/update", AccessType.ROLE_REQUIRED, DRIVER_ONLY),

                // 8. Notification-service & Promotion endpoints
                rule(parser, HttpMethod.POST, "/api/notifications/send", AccessType.ROLE_REQUIRED, ADMIN_ONLY),
                rule(parser, HttpMethod.GET, "/api/notifications/me", AccessType.ROLE_REQUIRED, ALL_ROLES),
                rule(parser, HttpMethod.GET, "/api/notifications/unread-count", AccessType.ROLE_REQUIRED, ALL_ROLES),
                rule(parser, HttpMethod.PUT, "/api/notifications/{id}/read", AccessType.ROLE_REQUIRED, ALL_ROLES),
                rule(parser, null, "/promotions/**", AccessType.ROLE_REQUIRED, ADMIN_ONLY),

                // 9. Chatbot-service endpoints
                rule(parser, HttpMethod.POST, "/chatbot/ask", AccessType.ROLE_REQUIRED, ALL_ROLES),
                rule(parser, HttpMethod.GET, "/chatbot/history/me", AccessType.ROLE_REQUIRED, ALL_ROLES),
                rule(parser, HttpMethod.GET, "/chatbot/history/{userId}", AccessType.ROLE_REQUIRED, ALL_ROLES),
                rule(parser, null, "/chatbot/knowledge/**", AccessType.ROLE_REQUIRED, ADMIN_ONLY),
                rule(parser, null, "/chatbot/knowledge", AccessType.ROLE_REQUIRED, ADMIN_ONLY)
        );
    }

    private RouteRule rule(PathPatternParser parser, HttpMethod method, String pattern,
                           AccessType type, Set<String> roles) {
        return new RouteRule(method, parser.parse(pattern), type, roles);
    }

    public RouteRule match(HttpMethod method, String path) {
        PathContainer container = PathContainer.parsePath(path);
        for (RouteRule rule : rules) {
            if ((rule.method() == null || rule.method().equals(method)) && rule.pattern().matches(container)) {
                return rule;
            }
        }
        // Default-deny: unmatched paths still require authenticated user
        return new RouteRule(method, null, AccessType.ROLE_REQUIRED, ALL_ROLES);
    }
}

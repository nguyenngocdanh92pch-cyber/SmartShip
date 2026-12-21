package vn.edu.apigateway;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import vn.edu.apigateway.security.RbacRuleRegistry;

import static org.assertj.core.api.Assertions.assertThat;

class RbacRuleRegistryTest {

    private final RbacRuleRegistry registry = new RbacRuleRegistry();

    @Test
    void internalRoutes_shouldAlwaysBeBlocked() {
        var rule = registry.match(HttpMethod.GET, "/internal/auth/users/1");
        assertThat(rule.accessType()).isEqualTo(RbacRuleRegistry.AccessType.BLOCKED);
    }

    @Test
    void publicRoutes_shouldBePublic() {
        assertThat(registry.match(HttpMethod.POST, "/auth/login").accessType()).isEqualTo(RbacRuleRegistry.AccessType.PUBLIC);
        assertThat(registry.match(HttpMethod.POST, "/auth/register").accessType()).isEqualTo(RbacRuleRegistry.AccessType.PUBLIC);
        assertThat(registry.match(HttpMethod.GET, "/shipments/payments/vnpay-return").accessType()).isEqualTo(RbacRuleRegistry.AccessType.PUBLIC);
        assertThat(registry.match(HttpMethod.GET, "/swagger-ui.html").accessType()).isEqualTo(RbacRuleRegistry.AccessType.PUBLIC);
        assertThat(registry.match(HttpMethod.GET, "/v3/api-docs/auth").accessType()).isEqualTo(RbacRuleRegistry.AccessType.PUBLIC);
    }

    @Test
    void adminRoutes_shouldAllowOnlyAdmin() {
        assertThat(registry.match(HttpMethod.GET, "/users/customers").allowedRoles()).containsExactly("ADMIN");
        assertThat(registry.match(HttpMethod.POST, "/promotions/send").allowedRoles()).containsExactly("ADMIN");
        assertThat(registry.match(HttpMethod.POST, "/chatbot/knowledge").allowedRoles()).containsExactly("ADMIN");
        assertThat(registry.match(HttpMethod.GET, "/shipments/admin/dashboard-stats").allowedRoles()).containsExactly("ADMIN");
    }

    @Test
    void driverAndSenderRoutes_shouldEnforceProperRoles() {
        assertThat(registry.match(HttpMethod.POST, "/location/update").allowedRoles()).containsExactly("DRIVER");
        assertThat(registry.match(HttpMethod.POST, "/shipments/5/accept").allowedRoles()).containsExactly("DRIVER");
        assertThat(registry.match(HttpMethod.PUT, "/users/me/kyc").allowedRoles()).containsExactly("DRIVER");
        assertThat(registry.match(HttpMethod.POST, "/shipments/").allowedRoles()).containsExactly("SENDER");
        assertThat(registry.match(HttpMethod.POST, "/shipments/payments/create-url").allowedRoles()).containsExactly("SENDER");
        assertThat(registry.match(HttpMethod.POST, "/auth/firebase-token").allowedRoles())
                .containsExactlyInAnyOrder("SENDER", "DRIVER", "ADMIN");
        assertThat(registry.match(HttpMethod.PUT, "/users/admin/drivers/42/reject").allowedRoles())
                .containsExactly("ADMIN");
    }
}

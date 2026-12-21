package vn.edu.shipmentservice.security;

public record SmartShipPrincipal(Long userId, String phoneNumber, String role) {
    public boolean isAdmin() {
        return "ADMIN".equalsIgnoreCase(role);
    }
}

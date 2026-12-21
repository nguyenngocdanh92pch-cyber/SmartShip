package vn.edu.chatbotservice.security;

public record SmartShipPrincipal(Long userId, String phoneNumber, String role) {
    public boolean isAdmin() {
        return "ADMIN".equalsIgnoreCase(role);
    }
}

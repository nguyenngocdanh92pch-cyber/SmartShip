package com.smartship.location_service.security;

public record SmartShipPrincipal(Long userId, String phoneNumber, String role) {
}

package com.smartship.userservice.security;

public record SmartShipPrincipal(Long userId, String phoneNumber, String role) {
}

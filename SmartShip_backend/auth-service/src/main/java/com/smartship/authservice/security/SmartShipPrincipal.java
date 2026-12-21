package com.smartship.authservice.security;

public record SmartShipPrincipal(Long userId, String phoneNumber, String role, String tokenJti) {
}

package com.smartship.authservice.controller;

import com.smartship.authservice.dto.*;
import com.smartship.authservice.entity.User;
import com.smartship.authservice.repository.UserRepository;
import com.smartship.authservice.security.SmartShipPrincipal;
import com.smartship.authservice.service.AuthService;
import com.smartship.authservice.service.FirebaseTokenService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;
    private final UserRepository userRepository;
    private final FirebaseTokenService firebaseTokenService;

    public AuthController(
            AuthService authService,
            UserRepository userRepository,
            FirebaseTokenService firebaseTokenService) {
        this.authService = authService;
        this.userRepository = userRepository;
        this.firebaseTokenService = firebaseTokenService;
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> registerUser(@Valid @RequestBody RegisterRequest request) {
        User created = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "message", "Đăng ký thành công!",
                "userId", created.getId(),
                "role", created.getRole().name(),
                "accountStatus", created.getAccountStatus().name()
        ));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(authService.refreshToken(request));
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(
            @AuthenticationPrincipal SmartShipPrincipal principal,
            @RequestBody(required = false) RefreshTokenRequest request) {
        String refreshToken = request != null ? request.getRefreshToken() : null;
        String jti = principal != null ? principal.tokenJti() : null;
        authService.logout(jti, refreshToken);
        return ResponseEntity.ok(Map.of("message", "Đăng xuất thành công!"));
    }

    @PostMapping("/firebase-token")
    public ResponseEntity<Map<String, Object>> createFirebaseToken(
            @AuthenticationPrincipal SmartShipPrincipal principal) {
        String customToken = firebaseTokenService.createCustomToken(principal.userId(), principal.role());
        return ResponseEntity.ok(Map.of(
                "customToken", customToken,
                "uid", String.valueOf(principal.userId()),
                "expiresInSeconds", 3600
        ));
    }

    @PutMapping("/me/info")
    public ResponseEntity<Map<String, String>> updateMyInfo(
            @AuthenticationPrincipal SmartShipPrincipal principal,
            @Valid @RequestBody UpdateProfileRequest request) {
        authService.updateUserInfo(principal.userId(), request.getFullName(), request.getPhone());
        return ResponseEntity.ok(Map.of("message", "Cập nhật thông tin thành công!"));
    }

    @PutMapping("/me/password")
    public ResponseEntity<Map<String, String>> changeMyPassword(
            @AuthenticationPrincipal SmartShipPrincipal principal,
            @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(principal.userId(), request);
        return ResponseEntity.ok(Map.of("message", "Đổi mật khẩu thành công! Vui lòng đăng nhập lại."));
    }

    @GetMapping("/admin/users")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Page<UserAuthResponse>> getAllUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(Math.max(page, 0), safeSize);
        Page<UserAuthResponse> result = userRepository.findAll(pageable)
                .map(u -> new UserAuthResponse(u.getId(), u.getFullName(), u.getPhoneNumber(), u.getRole().name()));
        return ResponseEntity.ok(result);
    }
}

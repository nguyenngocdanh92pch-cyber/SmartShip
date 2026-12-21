package com.smartship.authservice.service;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.smartship.authservice.config.FirebaseConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@Slf4j
@Service
public class FirebaseTokenService {

    private final FirebaseConfig firebaseConfig;

    public FirebaseTokenService(FirebaseConfig firebaseConfig) {
        this.firebaseConfig = firebaseConfig;
    }

    public String createCustomToken(Long userId, String role) {
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Thiếu thông tin định danh người dùng");
        }
        if (!firebaseConfig.isInitialized()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Firebase Auth chưa được cấu hình trên máy chủ");
        }

        String uid = String.valueOf(userId);
        String normalizedRole = role != null ? role.toUpperCase() : "SENDER";
        Map<String, Object> claims = Map.of(
                "role", normalizedRole,
                "userId", userId
        );

        try {
            return mintToken(uid, claims);
        } catch (FirebaseAuthException ex) {
            log.error("Failed to create Firebase custom token for userId={}: {}", userId, ex.getMessage());
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Không thể khởi tạo phiên xác thực Firebase lúc này");
        }
    }

    protected String mintToken(String uid, Map<String, Object> claims) throws FirebaseAuthException {
        return FirebaseAuth.getInstance().createCustomToken(uid, claims);
    }
}

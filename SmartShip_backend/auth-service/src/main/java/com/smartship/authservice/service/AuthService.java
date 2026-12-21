package com.smartship.authservice.service;

import com.smartship.authservice.config.RabbitMQConfig;
import com.smartship.authservice.dto.*;
import com.smartship.authservice.entity.User;
import com.smartship.authservice.exception.BusinessException;
import com.smartship.authservice.repository.UserRepository;
import com.smartship.authservice.security.CustomUserDetails;
import com.smartship.authservice.util.JwtUtil;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final AuthenticationManager authenticationManager;
    private final RabbitTemplate rabbitTemplate;
    private final TokenRevocationService tokenRevocationService;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JwtUtil jwtUtil,
                       AuthenticationManager authenticationManager,
                       RabbitTemplate rabbitTemplate,
                       TokenRevocationService tokenRevocationService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.authenticationManager = authenticationManager;
        this.rabbitTemplate = rabbitTemplate;
        this.tokenRevocationService = tokenRevocationService;
    }

    @Transactional
    public User register(RegisterRequest request) {
        if (userRepository.existsByPhoneNumber(request.getPhoneNumber())) {
            throw new BusinessException(HttpStatus.CONFLICT, "Số điện thoại đã được đăng ký");
        }

        User.Role role = parseSelfRegisterRole(request.getRole());

        User newUser = new User();
        newUser.setFullName(request.getFullName().trim());
        newUser.setPhoneNumber(request.getPhoneNumber().trim());
        newUser.setRole(role);
        newUser.setAccountStatus(role == User.Role.DRIVER ? User.AccountStatus.PENDING : User.AccountStatus.ACTIVE);
        newUser.setPasswordHash(passwordEncoder.encode(request.getPassword()));

        User savedUser = userRepository.save(newUser);

        Map<String, Object> profileData = new HashMap<>();
        profileData.put("userId", savedUser.getId());
        profileData.put("fullName", savedUser.getFullName());
        profileData.put("phone", savedUser.getPhoneNumber());
        profileData.put("role", savedUser.getRole().name());

        if (role == User.Role.DRIVER) {
            profileData.put("vehicleInfo", request.getVehicleInfo());
            profileData.put("cccdUrl", request.getCccdUrl());
            profileData.put("licenseUrl", request.getLicenseUrl());
        }

        runAfterCommit(() -> {
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.EVENTS_EXCHANGE,
                    RabbitMQConfig.RK_USER_REGISTERED,
                    profileData);
            log.info("Published user.registered event for userId={}", savedUser.getId());
        });

        return savedUser;
    }

    public AuthResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getPhoneNumber(), request.getPassword()));

        CustomUserDetails principal = (CustomUserDetails) authentication.getPrincipal();

        String accessToken = jwtUtil.generateAccessToken(
                principal.getUserId(),
                principal.getPhoneNumber(),
                principal.getRole().name());
        String refreshToken = jwtUtil.generateRefreshToken(
                principal.getUserId(),
                principal.getPhoneNumber(),
                principal.getRole().name());

        Claims refreshClaims = jwtUtil.parseClaims(refreshToken);
        tokenRevocationService.storeRefreshToken(
                refreshClaims.getId(),
                principal.getUserId(),
                jwtUtil.getRefreshExpirationMs());

        return AuthResponse.builder()
                .token(accessToken)
                .refreshToken(refreshToken)
                .role(principal.getRole().name())
                .id(principal.getUserId())
                .fullName(principal.getFullName())
                .phoneNumber(principal.getPhoneNumber())
                .message("Đăng nhập thành công!")
                .build();
    }

    public AuthResponse refreshToken(RefreshTokenRequest request) {
        Claims claims;
        try {
            claims = jwtUtil.parseClaims(request.getRefreshToken());
        } catch (JwtException | IllegalArgumentException ex) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "Refresh token không hợp lệ hoặc đã hết hạn");
        }

        if (!"REFRESH".equals(jwtUtil.extractTokenType(claims))) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "Token không phải là refresh token");
        }

        Long userId = jwtUtil.extractUserId(claims);
        String oldJti = claims.getId();
        if (!tokenRevocationService.isRefreshTokenActive(oldJti, userId)) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "Refresh token đã bị thu hồi");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "Tài khoản không tồn tại"));

        if (user.getAccountStatus() != User.AccountStatus.ACTIVE) {
            tokenRevocationService.revokeRefreshToken(oldJti);
            throw new BusinessException(HttpStatus.FORBIDDEN, "Tài khoản không ở trạng thái hoạt động");
        }

        tokenRevocationService.revokeRefreshToken(oldJti);

        String newAccessToken = jwtUtil.generateAccessToken(user.getId(), user.getPhoneNumber(), user.getRole().name());
        String newRefreshToken = jwtUtil.generateRefreshToken(user.getId(), user.getPhoneNumber(), user.getRole().name());
        Claims newRefreshClaims = jwtUtil.parseClaims(newRefreshToken);
        tokenRevocationService.storeRefreshToken(
                newRefreshClaims.getId(),
                user.getId(),
                jwtUtil.getRefreshExpirationMs());

        return AuthResponse.builder()
                .token(newAccessToken)
                .refreshToken(newRefreshToken)
                .role(user.getRole().name())
                .id(user.getId())
                .fullName(user.getFullName())
                .phoneNumber(user.getPhoneNumber())
                .message("Làm mới token thành công!")
                .build();
    }

    public void logout(String accessTokenJti, String refreshToken) {
        if (accessTokenJti != null && !accessTokenJti.isBlank()) {
            tokenRevocationService.blacklistAccessToken(accessTokenJti, jwtUtil.getAccessExpirationMs());
        }
        if (refreshToken != null && !refreshToken.isBlank()) {
            try {
                Claims claims = jwtUtil.parseClaims(refreshToken);
                tokenRevocationService.revokeRefreshToken(claims.getId());
            } catch (JwtException | IllegalArgumentException ignored) {
                log.debug("Ignoring invalid refresh token on logout");
            }
        }
    }

    @Transactional
    public User updateUserInfo(Long userId, String newFullName, String newPhone) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng"));

        if (userRepository.existsByPhoneNumberAndIdNot(newPhone, userId)) {
            throw new BusinessException(HttpStatus.CONFLICT, "Số điện thoại đã được sử dụng bởi tài khoản khác");
        }

        user.setFullName(newFullName.trim());
        user.setPhoneNumber(newPhone.trim());
        User savedUser = userRepository.save(user);

        UserUpdatedEvent event = new UserUpdatedEvent(userId, savedUser.getFullName(), savedUser.getPhoneNumber());
        runAfterCommit(() -> {
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.EVENTS_EXCHANGE,
                    RabbitMQConfig.RK_USER_UPDATED,
                    event);
            log.info("Published user.updated event for userId={}", userId);
        });

        return savedUser;
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Mật khẩu mới và xác nhận mật khẩu không khớp!");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng"));

        if (!passwordEncoder.matches(request.getOldPassword(), user.getPasswordHash())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Mật khẩu cũ không chính xác!");
        }

        if (passwordEncoder.matches(request.getNewPassword(), user.getPasswordHash())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Mật khẩu mới không được trùng mật khẩu cũ!");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        tokenRevocationService.invalidateAllUserTokens(userId, jwtUtil.getRefreshExpirationMs());
        log.info("Password changed and active tokens invalidated for userId={}", userId);
    }

    @Transactional
    public void syncAccountStatus(Long userId, String rawStatus) {
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) {
            log.warn("Received status change for unknown userId={}", userId);
            return;
        }
        User.AccountStatus newStatus = User.AccountStatus.valueOf(rawStatus.toUpperCase());
        user.setAccountStatus(newStatus);
        userRepository.save(user);
        if (newStatus == User.AccountStatus.LOCKED || newStatus == User.AccountStatus.REJECTED) {
            tokenRevocationService.invalidateAllUserTokens(userId, jwtUtil.getRefreshExpirationMs());
        }
        log.info("Synced account status userId={} -> {}", userId, newStatus);
    }

    private User.Role parseSelfRegisterRole(String rawRole) {
        try {
            User.Role role = User.Role.valueOf(rawRole.trim().toUpperCase());
            if (role == User.Role.ADMIN) {
                throw new BusinessException(HttpStatus.FORBIDDEN, "Không được phép tự đăng ký tài khoản ADMIN");
            }
            return role;
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Vai trò không hợp lệ. Chỉ chấp nhận SENDER hoặc DRIVER");
        }
    }

    private void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}

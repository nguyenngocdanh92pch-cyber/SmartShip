package com.smartship.authservice;

import com.smartship.authservice.config.RabbitMQConfig;
import com.smartship.authservice.dto.*;
import com.smartship.authservice.entity.User;
import com.smartship.authservice.exception.BusinessException;
import com.smartship.authservice.repository.UserRepository;
import com.smartship.authservice.security.CustomUserDetails;
import com.smartship.authservice.service.AuthService;
import com.smartship.authservice.service.TokenRevocationService;
import com.smartship.authservice.util.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private RabbitTemplate rabbitTemplate;
    @Mock private TokenRevocationService tokenRevocationService;

    private PasswordEncoder passwordEncoder;
    private JwtUtil jwtUtil;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(4);
        jwtUtil = new JwtUtil("TestSecretKeyMustBeAtLeast32BytesLongForHS256!", 60000, 120000);
        authService = new AuthService(userRepository, passwordEncoder, jwtUtil, authenticationManager, rabbitTemplate, tokenRevocationService);
    }

    @Test
    void login_shouldDelegateToDaoAuthenticationManagerAndReturnTokens() {
        User user = new User();
        user.setId(10L);
        user.setPhoneNumber("0912345678");
        user.setFullName("Nguyen Van A");
        user.setRole(User.Role.SENDER);
        user.setPasswordHash(passwordEncoder.encode("Secret@123"));
        user.setAccountStatus(User.AccountStatus.ACTIVE);

        CustomUserDetails details = new CustomUserDetails(user, User.AccountStatus.ACTIVE);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities()));

        LoginRequest req = new LoginRequest();
        req.setPhoneNumber("0912345678");
        req.setPassword("Secret@123");

        AuthResponse res = authService.login(req);

        assertThat(res.getId()).isEqualTo(10L);
        assertThat(res.getRole()).isEqualTo("SENDER");
        assertThat(res.getToken()).isNotBlank();
        assertThat(res.getRefreshToken()).isNotBlank();
        assertThat(jwtUtil.isTokenValid(res.getToken())).isTrue();
        verify(tokenRevocationService).storeRefreshToken(anyString(), eq(10L), eq(120000L));
    }

    @Test
    void login_shouldPropagateBadCredentialsFromAuthenticationManager() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("Bad credentials"));
        LoginRequest req = new LoginRequest();
        req.setPhoneNumber("0912345678");
        req.setPassword("wrong");

        assertThatThrownBy(() -> authService.login(req))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void register_shouldSaveDriverAsPendingAndPublishEvent() {
        RegisterRequest req = new RegisterRequest();
        req.setPhoneNumber("0933333333");
        req.setPassword("Password@123");
        req.setFullName("Tai Xe A");
        req.setRole("DRIVER");
        req.setVehicleInfo("{\"plate\":\"59A-12345\"}");

        when(userRepository.existsByPhoneNumber("0933333333")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(99L);
            return u;
        });

        User saved = authService.register(req);

        assertThat(saved.getId()).isEqualTo(99L);
        assertThat(saved.getAccountStatus()).isEqualTo(User.AccountStatus.PENDING);
        assertThat(passwordEncoder.matches("Password@123", saved.getPasswordHash())).isTrue();
        verify(rabbitTemplate).convertAndSend(eq(RabbitMQConfig.EVENTS_EXCHANGE), eq(RabbitMQConfig.RK_USER_REGISTERED), any(Object.class));
    }

    @Test
    void register_shouldRejectAdminSelfRegistrationAndDuplicatePhone() {
        RegisterRequest adminReq = new RegisterRequest();
        adminReq.setPhoneNumber("0944444444");
        adminReq.setPassword("Password@123");
        adminReq.setFullName("Hacker");
        adminReq.setRole("ADMIN");
        when(userRepository.existsByPhoneNumber("0944444444")).thenReturn(false);

        assertThatThrownBy(() -> authService.register(adminReq))
                .isInstanceOf(BusinessException.class)
                .extracting("status").isEqualTo(HttpStatus.FORBIDDEN);

        when(userRepository.existsByPhoneNumber("0944444444")).thenReturn(true);
        assertThatThrownBy(() -> authService.register(adminReq))
                .isInstanceOf(BusinessException.class)
                .extracting("status").isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void changePassword_shouldValidateOldPasswordAndInvalidateTokens() {
        User user = new User();
        user.setId(5L);
        user.setPasswordHash(passwordEncoder.encode("OldPass@123"));
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));

        ChangePasswordRequest req = new ChangePasswordRequest();
        req.setOldPassword("OldPass@123");
        req.setNewPassword("NewPass@456");
        req.setConfirmPassword("NewPass@456");

        authService.changePassword(5L, req);

        assertThat(passwordEncoder.matches("NewPass@456", user.getPasswordHash())).isTrue();
        verify(userRepository).save(user);
        verify(tokenRevocationService).invalidateAllUserTokens(eq(5L), anyLong());
    }
}

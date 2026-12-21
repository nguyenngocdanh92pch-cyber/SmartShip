package com.smartship.authservice;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartship.authservice.controller.AuthController;
import com.smartship.authservice.dto.RegisterRequest;
import com.smartship.authservice.entity.User;
import com.smartship.authservice.exception.GlobalExceptionHandler;
import com.smartship.authservice.repository.UserRepository;
import com.smartship.authservice.service.AuthService;
import com.smartship.authservice.service.FirebaseTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceApplicationTests {

    @Mock private AuthService authService;
    @Mock private UserRepository userRepository;
    @Mock private FirebaseTokenService firebaseTokenService;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new AuthController(authService, userRepository, firebaseTokenService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void register_shouldInvokeAuthServiceAndReturn201() throws Exception {
        User created = new User();
        created.setId(15L);
        created.setRole(User.Role.SENDER);
        created.setAccountStatus(User.AccountStatus.ACTIVE);
        when(authService.register(any(RegisterRequest.class))).thenReturn(created);

        RegisterRequest req = new RegisterRequest();
        req.setPhoneNumber("0912345678");
        req.setPassword("StrongPass@1");
        req.setFullName("Tran Van B");
        req.setRole("SENDER");

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(15))
                .andExpect(jsonPath("$.role").value("SENDER"));

        verify(authService, times(1)).register(any(RegisterRequest.class));
    }

    @Test
    void register_shouldRejectInvalidPhoneWeakPasswordAndAdminRole() throws Exception {
        RegisterRequest badReq = new RegisterRequest();
        badReq.setPhoneNumber("12345");
        badReq.setPassword("123");
        badReq.setFullName("");
        badReq.setRole("ADMIN");

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.phoneNumber").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists())
                .andExpect(jsonPath("$.fieldErrors.role").exists());

        verifyNoInteractions(authService);
    }
}

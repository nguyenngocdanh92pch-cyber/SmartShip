package com.smartship.authservice;

import com.smartship.authservice.entity.User;
import com.smartship.authservice.repository.UserRepository;
import com.smartship.authservice.security.CustomUserDetails;
import com.smartship.authservice.service.CustomDetailUsersService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.client.RestClient;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomDetailUsersServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RestClient restClient;

    private CustomDetailUsersService userDetailsService;

    @BeforeEach
    void setUp() {
        userDetailsService = new CustomDetailUsersService(userRepository, restClient);
    }

    @Test
    void loadUserByUsername_shouldMapRealRoleAndActiveStatusForAdmin() {
        User admin = new User();
        admin.setId(1L);
        admin.setPhoneNumber("0900000000");
        admin.setPasswordHash("hashed");
        admin.setFullName("Admin");
        admin.setRole(User.Role.ADMIN);
        admin.setAccountStatus(User.AccountStatus.ACTIVE);

        when(userRepository.findByPhoneNumber("0900000000")).thenReturn(Optional.of(admin));

        UserDetails details = userDetailsService.loadUserByUsername("0900000000");
        assertThat(details).isInstanceOf(CustomUserDetails.class);
        assertThat(details.getAuthorities()).extracting("authority").containsExactly("ROLE_ADMIN");
        assertThat(details.isEnabled()).isTrue();
        assertThat(details.isAccountNonLocked()).isTrue();
        verifyNoInteractions(restClient);
    }

    @Test
    void loadUserByUsername_shouldDisablePendingDriverAndLockLockedUser() {
        User pendingDriver = new User();
        pendingDriver.setId(2L);
        pendingDriver.setPhoneNumber("0911111111");
        pendingDriver.setPasswordHash("hashed");
        pendingDriver.setRole(User.Role.DRIVER);
        pendingDriver.setAccountStatus(User.AccountStatus.PENDING);

        when(userRepository.findByPhoneNumber("0911111111")).thenReturn(Optional.of(pendingDriver));
        when(restClient.get()).thenThrow(new RuntimeException("user-service offline"));

        UserDetails details = userDetailsService.loadUserByUsername("0911111111");
        assertThat(details.getAuthorities()).extracting("authority").containsExactly("ROLE_DRIVER");
        assertThat(details.isEnabled()).isFalse();
        assertThat(details.isAccountNonLocked()).isTrue();

        User lockedSender = new User();
        lockedSender.setId(3L);
        lockedSender.setPhoneNumber("0922222222");
        lockedSender.setPasswordHash("hashed");
        lockedSender.setRole(User.Role.SENDER);
        lockedSender.setAccountStatus(User.AccountStatus.LOCKED);

        when(userRepository.findByPhoneNumber("0922222222")).thenReturn(Optional.of(lockedSender));
        UserDetails lockedDetails = userDetailsService.loadUserByUsername("0922222222");
        assertThat(lockedDetails.isAccountNonLocked()).isFalse();
    }

    @Test
    void loadUserByUsername_shouldThrowWhenNotFound() {
        when(userRepository.findByPhoneNumber("0999999999")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> userDetailsService.loadUserByUsername("0999999999"))
                .isInstanceOf(UsernameNotFoundException.class);
    }
}

package com.smartship.authservice.service;

import com.smartship.authservice.entity.User;
import com.smartship.authservice.repository.UserRepository;
import com.smartship.authservice.security.CustomUserDetails;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Slf4j
@Service
public class CustomDetailUsersService implements UserDetailsService {

    private final UserRepository userRepository;
    private final RestClient userServiceRestClient;

    public CustomDetailUsersService(
            UserRepository userRepository,
            @Qualifier("userServiceRestClient") RestClient userServiceRestClient) {
        this.userRepository = userRepository;
        this.userServiceRestClient = userServiceRestClient;
    }

    @Override
    public UserDetails loadUserByUsername(String phoneNumber) throws UsernameNotFoundException {
        User user = userRepository.findByPhoneNumber(phoneNumber)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        User.AccountStatus effectiveStatus = resolveEffectiveStatus(user);
        return new CustomUserDetails(user, effectiveStatus);
    }

    private User.AccountStatus resolveEffectiveStatus(User user) {
        if (user.getRole() == User.Role.ADMIN) {
            return user.getAccountStatus();
        }
        try {
            String remoteStatus = userServiceRestClient.get()
                    .uri("/internal/users/status/{id}", user.getId())
                    .retrieve()
                    .body(String.class);

            if (remoteStatus != null && !remoteStatus.isBlank()) {
                User.AccountStatus parsed = parseStatusFailClosed(remoteStatus.trim());
                if (parsed != user.getAccountStatus()) {
                    user.setAccountStatus(parsed);
                    userRepository.save(user);
                }
                return parsed;
            }
        } catch (Exception ex) {
            log.warn("Could not fetch live status from user-service for userId={}; using local cached status={}",
                    user.getId(), user.getAccountStatus());
        }
        return user.getAccountStatus();
    }

    private User.AccountStatus parseStatusFailClosed(String rawStatus) {
        try {
            return User.AccountStatus.valueOf(rawStatus.toUpperCase());
        } catch (IllegalArgumentException ex) {
            log.warn("Unknown status '{}' returned from user-service; failing closed as LOCKED", rawStatus);
            return User.AccountStatus.LOCKED;
        }
    }
}

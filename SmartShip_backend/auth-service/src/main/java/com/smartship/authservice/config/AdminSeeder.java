package com.smartship.authservice.config;

import com.smartship.authservice.entity.User;
import com.smartship.authservice.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Profile("!test")
public class AdminSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminPhone;
    private final String adminPassword;
    private final String adminFullName;

    public AdminSeeder(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${admin.seed.phone:}") String adminPhone,
            @Value("${admin.seed.password:}") String adminPassword,
            @Value("${admin.seed.full-name:SmartShip System Admin}") String adminFullName) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminPhone = adminPhone;
        this.adminPassword = adminPassword;
        this.adminFullName = adminFullName;
    }

    @Override
    public void run(String... args) {
        if (adminPhone == null || adminPhone.isBlank() || adminPassword == null || adminPassword.isBlank()) {
            log.info("ADMIN_PHONE or ADMIN_INITIAL_PASSWORD not set; skipping admin seed.");
            return;
        }
        if (userRepository.existsByPhoneNumber(adminPhone)) {
            return;
        }
        User admin = new User();
        admin.setPhoneNumber(adminPhone);
        admin.setPasswordHash(passwordEncoder.encode(adminPassword));
        admin.setFullName(adminFullName);
        admin.setRole(User.Role.ADMIN);
        admin.setAccountStatus(User.AccountStatus.ACTIVE);
        userRepository.save(admin);
        log.info("Seeded initial ADMIN account for phone={}", adminPhone);
    }
}

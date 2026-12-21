package com.smartship.authservice.config;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Slf4j
@Configuration
public class FirebaseConfig {

    private final String credentialsPath;

    public FirebaseConfig(@Value("${firebase.credentials-path:}") String credentialsPath) {
        this.credentialsPath = credentialsPath;
    }

    @PostConstruct
    public void init() {
        if (credentialsPath == null || credentialsPath.isBlank()) {
            log.warn("FIREBASE_CREDENTIALS_PATH is not configured; Firebase custom token minting is disabled.");
            return;
        }
        Path path = Path.of(credentialsPath);
        if (!Files.exists(path)) {
            log.warn("Firebase credentials file not found at {}; Firebase custom token minting is disabled.", credentialsPath);
            return;
        }
        try (FileInputStream serviceAccount = new FileInputStream(path.toFile())) {
            FirebaseOptions options = FirebaseOptions.builder()
                    .setCredentials(GoogleCredentials.fromStream(serviceAccount))
                    .build();
            if (FirebaseApp.getApps().isEmpty()) {
                FirebaseApp.initializeApp(options);
                log.info("Initialized Firebase Admin SDK in auth-service successfully");
            }
        } catch (IOException e) {
            log.error("Failed to initialize Firebase Admin SDK in auth-service: {}", e.getMessage());
        }
    }

    public boolean isInitialized() {
        return !FirebaseApp.getApps().isEmpty();
    }
}

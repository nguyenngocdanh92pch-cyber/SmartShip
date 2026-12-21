package com.smartship.userservice.config;

import com.smartship.userservice.entity.TierConfig;
import com.smartship.userservice.repository.TierConfigRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Configuration
@Profile("!test")
public class DatabaseSeeder {

    @Bean
    public CommandLineRunner seedTierData(TierConfigRepository repository) {
        return args -> {
            Map<String, Integer> defaults = new LinkedHashMap<>();
            defaults.put("BRONZE", 0);
            defaults.put("SILVER", 2500);
            defaults.put("GOLD", 5000);
            defaults.put("PLATINUM", 10000);
            defaults.put("DIAMOND", 20000);

            int created = 0;
            for (Map.Entry<String, Integer> entry : defaults.entrySet()) {
                if (!repository.existsByTierNameIgnoreCase(entry.getKey())) {
                    TierConfig config = new TierConfig();
                    config.setTierName(entry.getKey());
                    config.setMinPoints(entry.getValue());
                    repository.save(config);
                    created++;
                }
            }
            if (created > 0) {
                log.info("Idempotently seeded {} default tier configs", created);
            }
        };
    }
}

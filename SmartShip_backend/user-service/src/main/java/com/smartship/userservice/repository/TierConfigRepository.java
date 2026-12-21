package com.smartship.userservice.repository;

import com.smartship.userservice.entity.TierConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TierConfigRepository extends JpaRepository<TierConfig, Long> {
    boolean existsByTierNameIgnoreCase(String tierName);
    Optional<TierConfig> findByTierNameIgnoreCase(String tierName);
}

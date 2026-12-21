package com.smartship.userservice.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartship.userservice.config.RabbitMQConfig;
import com.smartship.userservice.dto.TierConfigRequest;
import com.smartship.userservice.dto.UpdateKycRequest;
import com.smartship.userservice.dto.UpdateProfileRequest;
import com.smartship.userservice.dto.UserStatusChangedEvent;
import com.smartship.userservice.entity.ProcessedEvent;
import com.smartship.userservice.entity.TierConfig;
import com.smartship.userservice.entity.UserProfile;
import com.smartship.userservice.exception.BusinessException;
import com.smartship.userservice.repository.ProcessedEventRepository;
import com.smartship.userservice.repository.TierConfigRepository;
import com.smartship.userservice.repository.UserProfileRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class UserProfileService {

    private final UserProfileRepository profileRepository;
    private final TierConfigRepository configRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public UserProfileService(
            UserProfileRepository profileRepository,
            TierConfigRepository configRepository,
            ProcessedEventRepository processedEventRepository,
            RabbitTemplate rabbitTemplate,
            ObjectMapper objectMapper) {
        this.profileRepository = profileRepository;
        this.configRepository = configRepository;
        this.processedEventRepository = processedEventRepository;
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    public UserProfile getProfile(Long userId) {
        return profileRepository.findById(userId).orElse(null);
    }

    public Page<UserProfile> getUsersByRole(String role, Pageable pageable) {
        return profileRepository.findByRoleIgnoreCase(role, pageable);
    }

    public Map<String, Object> getDashboardStats() {
        long activeDrivers = profileRepository.countByRoleIgnoreCaseAndStatusIgnoreCase("DRIVER", "ACTIVE");
        long totalCustomers = profileRepository.countByRoleIgnoreCase("SENDER");
        return Map.of(
                "activeDrivers", activeDrivers,
                "totalCustomers", totalCustomers
        );
    }

    @Transactional
    public UserProfile updateMyProfile(Long userId, UpdateProfileRequest request) {
        UserProfile existing = profileRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Không tìm thấy hồ sơ người dùng"));

        if (request.getFullName() != null && !request.getFullName().isBlank()) {
            existing.setFullName(request.getFullName().trim());
        }
        if (request.getPhone() != null && !request.getPhone().isBlank()) {
            existing.setPhone(request.getPhone().trim());
        }
        if (request.getDefaultAddress() != null) {
            existing.setDefaultAddress(request.getDefaultAddress().trim());
        }
        if (request.getAvatarUrl() != null) {
            existing.setAvatarUrl(request.getAvatarUrl().trim());
        }
        if (request.getVehicleInfo() != null && !request.getVehicleInfo().isBlank()) {
            validateJson(request.getVehicleInfo());
            existing.setVehicleInfo(request.getVehicleInfo());
        }
        return profileRepository.save(existing);
    }

    @Transactional
    public UserProfile updateMyKyc(Long userId, UpdateKycRequest request) {
        UserProfile existing = profileRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Không tìm thấy hồ sơ người dùng"));

        if (!"DRIVER".equalsIgnoreCase(existing.getRole())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Chỉ tài khoản tài xế mới được cập nhật hồ sơ KYC");
        }

        boolean hasUpdate = false;
        if (request.getIdCardImageUrl() != null && !request.getIdCardImageUrl().isBlank()) {
            existing.setIdCardImageUrl(request.getIdCardImageUrl().trim());
            hasUpdate = true;
        }
        if (request.getIdCardBackUrl() != null && !request.getIdCardBackUrl().isBlank()) {
            existing.setIdCardBackUrl(request.getIdCardBackUrl().trim());
            hasUpdate = true;
        }
        if (request.getDriverLicenseUrl() != null && !request.getDriverLicenseUrl().isBlank()) {
            existing.setDriverLicenseUrl(request.getDriverLicenseUrl().trim());
            hasUpdate = true;
        }
        if (request.getVehicleRegUrl() != null && !request.getVehicleRegUrl().isBlank()) {
            existing.setVehicleRegUrl(request.getVehicleRegUrl().trim());
            hasUpdate = true;
        }
        if (request.getVehicleInfo() != null && !request.getVehicleInfo().isBlank()) {
            validateJson(request.getVehicleInfo());
            existing.setVehicleInfo(request.getVehicleInfo());
            hasUpdate = true;
        }

        if (!hasUpdate) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Cần cung cấp ít nhất một thông tin giấy tờ hoặc phương tiện");
        }

        boolean resubmittedFromRejected = "REJECTED".equalsIgnoreCase(existing.getStatus());
        if (resubmittedFromRejected) {
            existing.setStatus("PENDING");
        }

        UserProfile saved = profileRepository.save(existing);
        if (resubmittedFromRejected) {
            UserStatusChangedEvent event = new UserStatusChangedEvent(userId, "PENDING");
            runAfterCommit(() -> {
                rabbitTemplate.convertAndSend(
                        RabbitMQConfig.EVENTS_EXCHANGE,
                        RabbitMQConfig.RK_USER_STATUS_CHANGED,
                        event);
                log.info("Driver KYC resubmitted; published user.status.changed userId={} status=PENDING", userId);
            });
        }
        return saved;
    }

    @Transactional
    public void rejectDriver(Long userId, String reason) {
        UserProfile profile = profileRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Không tìm thấy hồ sơ tài xế"));
        if ("ADMIN".equalsIgnoreCase(profile.getRole())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Không thể từ chối tài khoản quản trị viên");
        }
        if (reason != null && !reason.isBlank()) {
            log.info("Admin rejecting driver userId={} reasonLength={}", userId, reason.trim().length());
        }
        updateDriverStatus(userId, "REJECTED");
    }

    @Transactional
    public UserProfile saveOrUpdateProfile(UserProfile profile) {
        return profileRepository.save(profile);
    }

    @Transactional
    public void addRewardPoints(Long userId, int points, boolean incrementOrderCount, String eventId) {
        if (points <= 0 || points > 100_000) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Số điểm thưởng phải lớn hơn 0 và không vượt quá 100.000");
        }
        if (eventId != null && !eventId.isBlank()) {
            if (processedEventRepository.existsById(eventId)) {
                log.info("Skipping duplicate points eventId={}", eventId);
                return;
            }
            processedEventRepository.save(new ProcessedEvent(eventId));
        }

        UserProfile profile = profileRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Không tìm thấy hồ sơ người dùng"));

        int currentPoints = profile.getRewardPoints() != null ? profile.getRewardPoints() : 0;
        long updatedPoints = (long) currentPoints + points;
        if (updatedPoints > Integer.MAX_VALUE) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Điểm thưởng vượt quá giới hạn tối đa");
        }

        profile.setRewardPoints((int) updatedPoints);
        if (incrementOrderCount) {
            int orders = profile.getTotalOrders() != null ? profile.getTotalOrders() : 0;
            profile.setTotalOrders(orders + 1);
        }
        recalculateTier(profile);
        profileRepository.save(profile);
        log.info("Awarded {} points to userId={}, newPoints={}, tier={}", points, userId, profile.getRewardPoints(), profile.getTier());
    }

    @Transactional
    public void updateDriverStatus(Long userId, String newStatus) {
        UserProfile profile = profileRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Không tìm thấy hồ sơ tài xế"));

        String normalized = newStatus.toUpperCase();
        if (!List.of("ACTIVE", "PENDING", "LOCKED", "REJECTED").contains(normalized)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Trạng thái không hợp lệ");
        }

        profile.setStatus(normalized);
        profileRepository.save(profile);

        UserStatusChangedEvent event = new UserStatusChangedEvent(userId, normalized);
        runAfterCommit(() -> {
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.EVENTS_EXCHANGE,
                    RabbitMQConfig.RK_USER_STATUS_CHANGED,
                    event);
            log.info("Published user.status.changed userId={} status={}", userId, normalized);
        });
    }

    @Transactional
    public void updateTierConfigsAndApply(List<TierConfigRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Danh sách cấu hình hạng không được trống");
        }

        Map<String, Integer> thresholds = new HashMap<>();
        thresholds.put("BRONZE", 0);
        thresholds.put("SILVER", 2500);
        thresholds.put("GOLD", 5000);
        thresholds.put("PLATINUM", 10000);
        thresholds.put("DIAMOND", 20000);

        for (TierConfigRequest req : requests) {
            thresholds.put(req.getTierName().toUpperCase(), req.getMinPoints());
        }

        int silver = thresholds.get("SILVER");
        int gold = thresholds.get("GOLD");
        int platinum = thresholds.get("PLATINUM");
        int diamond = thresholds.get("DIAMOND");

        if (!(0 <= silver && silver < gold && gold < platinum && platinum < diamond)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "Mốc điểm phải tăng dần nghiêm ngặt: BRONZE (0) <= SILVER < GOLD < PLATINUM < DIAMOND");
        }

        for (Map.Entry<String, Integer> entry : thresholds.entrySet()) {
            TierConfig config = configRepository.findByTierNameIgnoreCase(entry.getKey())
                    .orElseGet(TierConfig::new);
            config.setTierName(entry.getKey());
            config.setMinPoints(entry.getValue());
            configRepository.save(config);
        }

        profileRepository.updateAllUserTiers(silver, gold, platinum, diamond);
    }

    private void recalculateTier(UserProfile profile) {
        List<TierConfig> configs = configRepository.findAll(Sort.by(Sort.Direction.DESC, "minPoints"));
        int points = profile.getRewardPoints() != null ? profile.getRewardPoints() : 0;
        for (TierConfig config : configs) {
            if (points >= config.getMinPoints()) {
                profile.setTier(config.getTierName());
                return;
            }
        }
        profile.setTier("BRONZE");
    }

    private void validateJson(String rawJson) {
        try {
            objectMapper.readTree(rawJson);
        } catch (Exception ex) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "vehicleInfo phải là chuỗi JSON hợp lệ");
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

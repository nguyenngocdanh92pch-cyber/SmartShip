package com.smartship.userservice.listener;

import com.smartship.userservice.config.RabbitMQConfig;
import com.smartship.userservice.dto.PointsAwardedEvent;
import com.smartship.userservice.dto.UserUpdatedEvent;
import com.smartship.userservice.entity.UserProfile;
import com.smartship.userservice.service.UserProfileService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
public class UserProfileListener {

    private final UserProfileService profileService;

    public UserProfileListener(UserProfileService profileService) {
        this.profileService = profileService;
    }

    @RabbitListener(queues = RabbitMQConfig.PROFILE_QUEUE)
    public void receiveProfileCreationRequest(Map<String, Object> profileData) {
        if (profileData == null || profileData.get("userId") == null) {
            throw new AmqpRejectAndDontRequeueException("Missing userId in profile creation payload");
        }
        Long userId;
        try {
            userId = Long.valueOf(profileData.get("userId").toString());
        } catch (NumberFormatException ex) {
            throw new AmqpRejectAndDontRequeueException("Invalid userId format in profile creation payload", ex);
        }

        String role = profileData.get("role") != null ? profileData.get("role").toString().toUpperCase() : "SENDER";
        UserProfile existing = profileService.getProfile(userId);
        if (existing != null) {
            log.info("Profile already exists for userId={}, ignoring duplicate event", userId);
            return;
        }

        UserProfile newProfile = new UserProfile();
        newProfile.setUserId(userId);
        newProfile.setRole(role);
        newProfile.setRewardPoints(0);
        newProfile.setTotalOrders(0);
        newProfile.setTier("BRONZE");
        if (profileData.get("fullName") != null) {
            newProfile.setFullName(profileData.get("fullName").toString());
        }
        if (profileData.get("phone") != null) {
            newProfile.setPhone(profileData.get("phone").toString());
        }

        if ("DRIVER".equalsIgnoreCase(role)) {
            newProfile.setStatus("PENDING");
            if (profileData.get("cccdUrl") != null) {
                newProfile.setIdCardImageUrl(profileData.get("cccdUrl").toString());
            }
            if (profileData.get("licenseUrl") != null) {
                newProfile.setDriverLicenseUrl(profileData.get("licenseUrl").toString());
            }
            if (profileData.get("vehicleInfo") != null) {
                newProfile.setVehicleInfo(profileData.get("vehicleInfo").toString());
            }
        } else {
            newProfile.setStatus("ACTIVE");
        }

        profileService.saveOrUpdateProfile(newProfile);
        log.info("Created profile userId={} role={} status={}", userId, role, newProfile.getStatus());
    }

    @RabbitListener(queues = RabbitMQConfig.PROFILE_UPDATE_QUEUE)
    public void receiveProfileUpdateRequest(UserUpdatedEvent event) {
        if (event == null || event.getUserId() == null) {
            throw new AmqpRejectAndDontRequeueException("Invalid UserUpdatedEvent payload");
        }
        UserProfile existing = profileService.getProfile(event.getUserId());
        if (existing == null) {
            log.warn("Profile not found yet for userId={}, triggering retry before DLQ", event.getUserId());
            throw new IllegalStateException("Profile not found for userId=" + event.getUserId());
        }
        existing.setFullName(event.getFullName());
        existing.setPhone(event.getPhone());
        profileService.saveOrUpdateProfile(existing);
        log.info("Synced profile update for userId={}", event.getUserId());
    }

    @RabbitListener(queues = RabbitMQConfig.POINTS_AWARD_QUEUE)
    public void receivePointsAwardedEvent(PointsAwardedEvent event) {
        if (event == null || event.getUserId() == null || event.getPoints() <= 0) {
            throw new AmqpRejectAndDontRequeueException("Invalid PointsAwardedEvent payload");
        }
        profileService.addRewardPoints(
                event.getUserId(),
                event.getPoints(),
                event.isIncrementOrderCount(),
                event.getEventId());
    }
}

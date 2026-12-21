package com.smartship.userservice;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartship.userservice.config.RabbitMQConfig;
import com.smartship.userservice.dto.TierConfigRequest;
import com.smartship.userservice.dto.UpdateProfileRequest;
import com.smartship.userservice.entity.TierConfig;
import com.smartship.userservice.entity.UserProfile;
import com.smartship.userservice.exception.BusinessException;
import com.smartship.userservice.repository.ProcessedEventRepository;
import com.smartship.userservice.repository.TierConfigRepository;
import com.smartship.userservice.repository.UserProfileRepository;
import com.smartship.userservice.service.GcsService;
import com.smartship.userservice.service.UserProfileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.domain.Sort;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceApplicationTests {

    @Mock private UserProfileRepository profileRepository;
    @Mock private TierConfigRepository tierConfigRepository;
    @Mock private ProcessedEventRepository processedEventRepository;
    @Mock private RabbitTemplate rabbitTemplate;

    private UserProfileService service;

    @BeforeEach
    void setUp() {
        service = new UserProfileService(
                profileRepository, tierConfigRepository, processedEventRepository, rabbitTemplate, new ObjectMapper());
    }

    @Test
    void updateMyProfile_shouldPreventMassAssignmentAndPreserveUnchangedFields() {
        UserProfile existing = new UserProfile();
        existing.setUserId(10L);
        existing.setStatus("PENDING");
        existing.setTier("BRONZE");
        existing.setRewardPoints(500);
        existing.setRole("DRIVER");
        existing.setDefaultAddress("Old Address");

        when(profileRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(profileRepository.save(any(UserProfile.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setFullName("New Name");

        UserProfile updated = service.updateMyProfile(10L, req);

        assertThat(updated.getFullName()).isEqualTo("New Name");
        assertThat(updated.getStatus()).isEqualTo("PENDING");
        assertThat(updated.getTier()).isEqualTo("BRONZE");
        assertThat(updated.getRewardPoints()).isEqualTo(500);
        assertThat(updated.getDefaultAddress()).isEqualTo("Old Address");
    }

    @Test
    void addRewardPoints_shouldBeIdempotentAndUpgradeTier() {
        UserProfile profile = new UserProfile();
        profile.setUserId(20L);
        profile.setRewardPoints(2400);
        profile.setTotalOrders(3);
        profile.setTier("BRONZE");

        TierConfig silver = new TierConfig();
        silver.setTierName("SILVER");
        silver.setMinPoints(2500);

        when(processedEventRepository.existsById("delivered:100")).thenReturn(false).thenReturn(true);
        when(profileRepository.findById(20L)).thenReturn(Optional.of(profile));
        when(tierConfigRepository.findAll(any(Sort.class))).thenReturn(List.of(silver));

        service.addRewardPoints(20L, 200, true, "delivered:100");
        assertThat(profile.getRewardPoints()).isEqualTo(2600);
        assertThat(profile.getTotalOrders()).isEqualTo(4);
        assertThat(profile.getTier()).isEqualTo("SILVER");

        // Second identical event must be ignored
        service.addRewardPoints(20L, 200, true, "delivered:100");
        assertThat(profile.getRewardPoints()).isEqualTo(2600);
        verify(profileRepository, times(1)).save(profile);
    }

    @Test
    void updateDriverStatus_shouldPublishEventToRabbitMQ() {
        UserProfile driver = new UserProfile();
        driver.setUserId(30L);
        driver.setStatus("PENDING");
        when(profileRepository.findById(30L)).thenReturn(Optional.of(driver));

        service.updateDriverStatus(30L, "ACTIVE");

        assertThat(driver.getStatus()).isEqualTo("ACTIVE");
        verify(rabbitTemplate).convertAndSend(eq(RabbitMQConfig.EVENTS_EXCHANGE), eq(RabbitMQConfig.RK_USER_STATUS_CHANGED), any(Object.class));
    }

    @Test
    void updateTierConfigs_shouldRejectNonMonotonicThresholds() {
        List<TierConfigRequest> invalid = List.of(
                new TierConfigRequest("SILVER", 6000),
                new TierConfigRequest("GOLD", 5000));

        assertThatThrownBy(() -> service.updateTierConfigsAndApply(invalid))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("tăng dần");
    }

    @Test
    void gcsImageDetector_shouldAcceptJpegPngAndRejectHtml() {
        byte[] jpeg = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00};
        byte[] png = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        byte[] html = "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8);

        assertThat(GcsService.detectImageType(jpeg, jpeg.length).mimeType()).isEqualTo("image/jpeg");
        assertThat(GcsService.detectImageType(png, png.length).mimeType()).isEqualTo("image/png");
        assertThat(GcsService.detectImageType(html, html.length)).isNull();
    }
}

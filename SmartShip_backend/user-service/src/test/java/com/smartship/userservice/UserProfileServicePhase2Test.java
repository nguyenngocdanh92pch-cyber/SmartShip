package com.smartship.userservice;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartship.userservice.config.RabbitMQConfig;
import com.smartship.userservice.dto.UpdateKycRequest;
import com.smartship.userservice.entity.UserProfile;
import com.smartship.userservice.exception.BusinessException;
import com.smartship.userservice.repository.ProcessedEventRepository;
import com.smartship.userservice.repository.TierConfigRepository;
import com.smartship.userservice.repository.UserProfileRepository;
import com.smartship.userservice.service.UserProfileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserProfileServicePhase2Test {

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
    void updateMyKyc_shouldUpdateDocumentsAndResetRejectedDriverToPending() {
        UserProfile driver = new UserProfile();
        driver.setUserId(40L);
        driver.setRole("DRIVER");
        driver.setStatus("REJECTED");

        when(profileRepository.findById(40L)).thenReturn(Optional.of(driver));
        when(profileRepository.save(any(UserProfile.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateKycRequest req = new UpdateKycRequest();
        req.setIdCardImageUrl("https://storage.googleapis.com/bucket/id-front.jpg");
        req.setDriverLicenseUrl("https://storage.googleapis.com/bucket/license.jpg");
        req.setVehicleInfo("{\"make\":\"Honda Winner\",\"plate\":\"59C-123.45\"}");

        UserProfile updated = service.updateMyKyc(40L, req);

        assertThat(updated.getIdCardImageUrl()).isEqualTo("https://storage.googleapis.com/bucket/id-front.jpg");
        assertThat(updated.getDriverLicenseUrl()).isEqualTo("https://storage.googleapis.com/bucket/license.jpg");
        assertThat(updated.getVehicleInfo()).isEqualTo("{\"make\":\"Honda Winner\",\"plate\":\"59C-123.45\"}");
        assertThat(updated.getStatus()).isEqualTo("PENDING");
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitMQConfig.EVENTS_EXCHANGE),
                eq(RabbitMQConfig.RK_USER_STATUS_CHANGED),
                any(Object.class));
    }

    @Test
    void updateMyKyc_shouldForbidSenderAccounts() {
        UserProfile sender = new UserProfile();
        sender.setUserId(41L);
        sender.setRole("SENDER");
        sender.setStatus("ACTIVE");
        when(profileRepository.findById(41L)).thenReturn(Optional.of(sender));

        UpdateKycRequest req = new UpdateKycRequest();
        req.setIdCardImageUrl("https://storage.googleapis.com/bucket/id.jpg");

        assertThatThrownBy(() -> service.updateMyKyc(41L, req))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void updateMyKyc_shouldRejectEmptyPayloadAndInvalidVehicleJson() {
        UserProfile driver = new UserProfile();
        driver.setUserId(42L);
        driver.setRole("DRIVER");
        driver.setStatus("PENDING");
        when(profileRepository.findById(42L)).thenReturn(Optional.of(driver));

        assertThatThrownBy(() -> service.updateMyKyc(42L, new UpdateKycRequest()))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

        UpdateKycRequest badJson = new UpdateKycRequest();
        badJson.setVehicleInfo("not-json");
        assertThatThrownBy(() -> service.updateMyKyc(42L, badJson))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void rejectDriver_shouldMarkRejectedAndPublishStatusEvent() {
        UserProfile driver = new UserProfile();
        driver.setUserId(50L);
        driver.setRole("DRIVER");
        driver.setStatus("PENDING");
        when(profileRepository.findById(50L)).thenReturn(Optional.of(driver));

        service.rejectDriver(50L, "Ảnh bằng lái bị mờ");

        assertThat(driver.getStatus()).isEqualTo("REJECTED");
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitMQConfig.EVENTS_EXCHANGE),
                eq(RabbitMQConfig.RK_USER_STATUS_CHANGED),
                any(Object.class));
    }

    @Test
    void rejectDriver_shouldForbidRejectingAdmin() {
        UserProfile admin = new UserProfile();
        admin.setUserId(1L);
        admin.setRole("ADMIN");
        admin.setStatus("ACTIVE");
        when(profileRepository.findById(1L)).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> service.rejectDriver(1L, "Test"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        verifyNoInteractions(rabbitTemplate);
    }
}

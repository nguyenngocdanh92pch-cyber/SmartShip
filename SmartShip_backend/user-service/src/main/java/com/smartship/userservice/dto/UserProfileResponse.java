package com.smartship.userservice.dto;

import com.smartship.userservice.entity.UserProfile;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class UserProfileResponse {
    private Long userId;
    private String fullName;
    private String phone;
    private String role;
    private String avatarUrl;
    private String defaultAddress;
    private String idCardImageUrl;
    private String idCardBackUrl;
    private String driverLicenseUrl;
    private String vehicleRegUrl;
    private String vehicleInfo;
    private Integer rewardPoints;
    private Integer totalOrders;
    private String tier;
    private String status;

    public static UserProfileResponse fromEntity(UserProfile p) {
        return UserProfileResponse.builder()
                .userId(p.getUserId())
                .fullName(p.getFullName())
                .phone(p.getPhone())
                .role(p.getRole())
                .avatarUrl(p.getAvatarUrl())
                .defaultAddress(p.getDefaultAddress())
                .idCardImageUrl(p.getIdCardImageUrl())
                .idCardBackUrl(p.getIdCardBackUrl())
                .driverLicenseUrl(p.getDriverLicenseUrl())
                .vehicleRegUrl(p.getVehicleRegUrl())
                .vehicleInfo(p.getVehicleInfo())
                .rewardPoints(p.getRewardPoints())
                .totalOrders(p.getTotalOrders())
                .tier(p.getTier())
                .status(p.getStatus())
                .build();
    }
}

package com.smartship.userservice.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "user_profiles")
@Getter
@Setter
public class UserProfile {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "full_name", length = 100)
    private String fullName;

    @Column(name = "phone", length = 15)
    private String phone;

    @Column(name = "role", length = 20)
    private String role = "SENDER";

    private String avatarUrl;
    private String defaultAddress;
    private String idCardImageUrl;
    private String driverLicenseUrl;

    @Column(name = "id_card_back_url")
    private String idCardBackUrl;

    @Column(name = "vehicle_reg_url")
    private String vehicleRegUrl;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String vehicleInfo;

    @Column(name = "reward_points", nullable = false)
    private Integer rewardPoints = 0;

    @Column(name = "total_orders", nullable = false)
    private Integer totalOrders = 0;

    @Column(name = "tier", nullable = false, length = 20)
    private String tier = "BRONZE";

    @Column(name = "status", nullable = false, length = 20)
    private String status = "ACTIVE";

    @Version
    private Long version;
}

package vn.edu.shipmentservice.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.locationtech.jts.geom.Point;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "shipments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Shipment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sender_id", nullable = false)
    private Long senderId;

    @Column(name = "driver_id")
    private Long driverId;

    @Column(name = "pickup_address", nullable = false)
    private String pickupAddress;

    @Column(name = "pickup_location", columnDefinition = "geometry(Point,4326)")
    private Point pickupLocation;

    @Column(name = "delivery_address", nullable = false)
    private String deliveryAddress;

    @Column(name = "delivery_location", columnDefinition = "geometry(Point,4326)")
    private Point deliveryLocation;

    @Column(name = "package_description")
    private String packageDescription;

    @Column(name = "package_value")
    private BigDecimal packageValue;

    @Column(name = "shipping_cost", nullable = false)
    private BigDecimal shippingCost;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ShipmentStatus status = ShipmentStatus.WAITING_PAYMENT;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "republished_at")
    private LocalDateTime republishedAt;

    @Column(name = "vehicle_type")
    private String vehicleType;

    @Column(name = "driver_license_plate")
    private String driverLicensePlate;

    @Column(name = "driver_vehicle_brand")
    private String driverVehicleBrand;

    @Column(name = "driver_vehicle_model")
    private String driverVehicleModel;

    @Column(name = "driver_vehicle_color")
    private String driverVehicleColor;

    @Column(name = "accepted_at")
    private LocalDateTime acceptedAt;

    @Column(name = "picked_up_at")
    private LocalDateTime pickedUpAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Builder.Default
    @OneToMany(mappedBy = "shipment", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PackageImage> packageImages = new ArrayList<>();

    @Column(name = "rating")
    private Integer rating;

    @Column(name = "applied_voucher_code")
    private String appliedVoucherCode;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "transaction_no")
    private String transactionNo;

    @Version
    private Long version;
}

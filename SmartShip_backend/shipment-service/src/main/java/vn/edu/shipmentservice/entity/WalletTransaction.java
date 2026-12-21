package vn.edu.shipmentservice.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "wallet_transaction",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_wallet_tx_driver_shipment_type",
                columnNames = {"driver_id", "shipment_id", "tx_type"}
        )
)
@Getter
@Setter
@NoArgsConstructor
public class WalletTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "driver_id", nullable = false)
    private Long driverId;

    @Column(name = "shipment_id")
    private Long shipmentId;

    @Column(name = "tx_type", nullable = false, length = 30)
    private String type = "TASK_REWARD";

    @Column(nullable = false)
    private BigDecimal amount;

    private String description;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}

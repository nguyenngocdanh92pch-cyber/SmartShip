package vn.edu.shipmentservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.shipmentservice.entity.WalletTransaction;

import java.time.LocalDateTime;
import java.util.List;

public interface WalletTransactionRepository extends JpaRepository<WalletTransaction, Long> {

    List<WalletTransaction> findByDriverIdOrderByCreatedAtDesc(Long driverId);

    boolean existsByDriverIdAndShipmentIdAndType(Long driverId, Long shipmentId, String type);

    @Query("SELECT t FROM WalletTransaction t WHERE t.driverId = :driverId " +
            "AND t.createdAt >= :startDate AND t.createdAt <= :endDate")
    List<WalletTransaction> findTransactionsByPeriod(
            @Param("driverId") Long driverId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate);
}

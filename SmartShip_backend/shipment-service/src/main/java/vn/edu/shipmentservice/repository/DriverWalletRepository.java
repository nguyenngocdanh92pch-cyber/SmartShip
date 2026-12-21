package vn.edu.shipmentservice.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.shipmentservice.entity.DriverWallet;

import java.util.Optional;

public interface DriverWalletRepository extends JpaRepository<DriverWallet, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM DriverWallet w WHERE w.driverId = :driverId")
    Optional<DriverWallet> findByDriverIdForUpdate(@Param("driverId") Long driverId);
}

package vn.edu.shipmentservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.shipmentservice.entity.Voucher;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface VoucherRepository extends JpaRepository<Voucher, Long> {

    Optional<Voucher> findByCode(String code);

    @Query("SELECT v FROM Voucher v WHERE v.isActive = true AND v.validUntil > CURRENT_TIMESTAMP AND v.usedCount < v.usageLimit ORDER BY v.id DESC")
    List<Voucher> findAvailableVouchers();

    @Modifying
    @Query("UPDATE Voucher v SET v.usedCount = v.usedCount + 1 " +
            "WHERE v.code = :code AND v.isActive = true AND v.validUntil > :now AND v.usedCount < v.usageLimit")
    int redeemVoucherAtomically(@Param("code") String code, @Param("now") LocalDateTime now);
}

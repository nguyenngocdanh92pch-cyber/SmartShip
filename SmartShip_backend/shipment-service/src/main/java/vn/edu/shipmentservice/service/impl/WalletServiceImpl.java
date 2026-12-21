package vn.edu.shipmentservice.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.shipmentservice.entity.DriverWallet;
import vn.edu.shipmentservice.entity.WalletTransaction;
import vn.edu.shipmentservice.repository.DriverWalletRepository;
import vn.edu.shipmentservice.repository.WalletTransactionRepository;
import vn.edu.shipmentservice.service.WalletService;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class WalletServiceImpl implements WalletService {

    public static final String TX_TYPE_TASK_REWARD = "TASK_REWARD";
    public static final String TX_TYPE_WITHDRAWAL = "WITHDRAWAL";

    private final DriverWalletRepository walletRepository;
    private final WalletTransactionRepository transactionRepository;

    @Override
    @Transactional
    public void addMoneyForTask(Long driverId, Long shipmentId, BigDecimal amount, String description) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Số tiền thưởng phải lớn hơn 0");
        }
        if (shipmentId != null && transactionRepository.existsByDriverIdAndShipmentIdAndType(driverId, shipmentId, TX_TYPE_TASK_REWARD)) {
            log.warn("Duplicate reward attempt blocked for driverId={} shipmentId={}", driverId, shipmentId);
            return;
        }

        DriverWallet wallet = walletRepository.findByDriverIdForUpdate(driverId)
                .orElseGet(() -> walletRepository.save(DriverWallet.builder()
                        .driverId(driverId)
                        .balance(BigDecimal.ZERO)
                        .lastUpdated(LocalDateTime.now())
                        .build()));

        wallet.setBalance(wallet.getBalance().add(amount));
        wallet.setLastUpdated(LocalDateTime.now());
        walletRepository.save(wallet);

        WalletTransaction tx = new WalletTransaction();
        tx.setDriverId(driverId);
        tx.setShipmentId(shipmentId);
        tx.setType(TX_TYPE_TASK_REWARD);
        tx.setAmount(amount);
        tx.setDescription(description);
        transactionRepository.save(tx);
    }

    @Override
    @Transactional
    public boolean withdrawMoney(Long driverId, BigDecimal amount, String bankInfo) {
        if (amount == null || amount.compareTo(new BigDecimal("50000")) < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Số tiền rút tối thiểu là 50.000đ");
        }

        DriverWallet wallet = walletRepository.findByDriverIdForUpdate(driverId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ví tài xế chưa có số dư"));

        if (wallet.getBalance().compareTo(amount) < 0) {
            return false;
        }

        wallet.setBalance(wallet.getBalance().subtract(amount));
        wallet.setLastUpdated(LocalDateTime.now());
        walletRepository.save(wallet);

        WalletTransaction tx = new WalletTransaction();
        tx.setDriverId(driverId);
        tx.setShipmentId(null);
        tx.setType(TX_TYPE_WITHDRAWAL);
        tx.setAmount(amount.negate());
        tx.setDescription("Rút tiền về ngân hàng: " + bankInfo.trim());
        transactionRepository.save(tx);

        return true;
    }
}

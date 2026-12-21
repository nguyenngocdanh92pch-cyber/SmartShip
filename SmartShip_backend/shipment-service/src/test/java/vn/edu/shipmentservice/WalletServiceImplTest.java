package vn.edu.shipmentservice;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.shipmentservice.entity.DriverWallet;
import vn.edu.shipmentservice.entity.WalletTransaction;
import vn.edu.shipmentservice.repository.DriverWalletRepository;
import vn.edu.shipmentservice.repository.WalletTransactionRepository;
import vn.edu.shipmentservice.service.impl.WalletServiceImpl;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WalletServiceImplTest {

    @Mock private DriverWalletRepository walletRepository;
    @Mock private WalletTransactionRepository transactionRepository;

    private WalletServiceImpl walletService;

    @BeforeEach
    void setUp() {
        walletService = new WalletServiceImpl(walletRepository, transactionRepository);
    }

    @Test
    void addMoneyForTask_shouldBlockDuplicateRewardForSameShipment() {
        when(transactionRepository.existsByDriverIdAndShipmentIdAndType(7L, 50L, WalletServiceImpl.TX_TYPE_TASK_REWARD))
                .thenReturn(true);

        walletService.addMoneyForTask(7L, 50L, new BigDecimal("4000"), "Thưởng lấy hàng");

        verifyNoInteractions(walletRepository);
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void withdrawMoney_shouldEnforceMinimumAndSufficientBalance() {
        assertThatThrownBy(() -> walletService.withdrawMoney(7L, new BigDecimal("10000"), "VCB 123"))
                .isInstanceOf(ResponseStatusException.class);

        DriverWallet wallet = DriverWallet.builder().driverId(7L).balance(new BigDecimal("100000")).build();
        when(walletRepository.findByDriverIdForUpdate(7L)).thenReturn(Optional.of(wallet));

        assertThat(walletService.withdrawMoney(7L, new BigDecimal("200000"), "VCB 123")).isFalse();
        assertThat(wallet.getBalance()).isEqualByComparingTo("100000");

        assertThat(walletService.withdrawMoney(7L, new BigDecimal("60000"), "VCB 123")).isTrue();
        assertThat(wallet.getBalance()).isEqualByComparingTo("40000");
        verify(transactionRepository).save(any(WalletTransaction.class));
    }
}

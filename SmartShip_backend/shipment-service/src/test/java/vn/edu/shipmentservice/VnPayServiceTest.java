package vn.edu.shipmentservice;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.shipmentservice.entity.Shipment;
import vn.edu.shipmentservice.entity.ShipmentStatus;
import vn.edu.shipmentservice.repository.ShipmentRepository;
import vn.edu.shipmentservice.service.ShipmentEventPublisher;
import vn.edu.shipmentservice.service.VnPayService;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VnPayServiceTest {

    private static final String TMN_CODE = "TEST_TMN";
    private static final String HASH_SECRET = "TestVnPayHashSecretKeyForUnitTesting123456";

    @Mock private ShipmentRepository shipmentRepository;
    @Mock private ShipmentEventPublisher eventPublisher;

    private VnPayService vnPayService;

    @BeforeEach
    void setUp() {
        vnPayService = new VnPayService(
                TMN_CODE, HASH_SECRET,
                "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html",
                "http://localhost:8080/shipments/payments/vnpay-return",
                shipmentRepository, eventPublisher);
    }

    @Test
    void createPaymentUrl_shouldUseServerSideCostAndRejectNonOwner() {
        Shipment s = Shipment.builder()
                .id(101L).senderId(5L).shippingCost(new BigDecimal("35000"))
                .status(ShipmentStatus.WAITING_PAYMENT).build();
        when(shipmentRepository.findById(101L)).thenReturn(Optional.of(s));

        String url = vnPayService.createPaymentUrl(101L, 5L, "127.0.0.1");
        assertThat(url).contains("vnp_Amount=3500000").contains("vnp_SecureHash=").contains("vnp_ExpireDate=");

        assertThatThrownBy(() -> vnPayService.createPaymentUrl(101L, 999L, "127.0.0.1"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("không có quyền");
    }

    @Test
    void handleCallback_shouldRejectForgedOrMissingSignature() {
        Map<String, String> forged = Map.of(
                "vnp_TmnCode", TMN_CODE,
                "vnp_ResponseCode", "00",
                "vnp_TxnRef", "101_1700000",
                "vnp_Amount", "3500000",
                "vnp_SecureHash", "forged_hash_value");

        VnPayService.PaymentCallbackResult res = vnPayService.handleCallback(forged);
        assertThat(res.success()).isFalse();
        assertThat(res.rspCode()).isEqualTo("97");
        verifyNoInteractions(shipmentRepository);
    }

    @Test
    void handleCallback_shouldAcceptValidSignedCallbackAndRejectAmountMismatch() {
        Shipment s = Shipment.builder()
                .id(101L).senderId(5L).shippingCost(new BigDecimal("35000"))
                .status(ShipmentStatus.WAITING_PAYMENT).build();
        when(shipmentRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(s));

        // 1. Tampered amount with valid signature -> rejected (04)
        Map<String, String> tamperedAmt = new TreeMap<>();
        tamperedAmt.put("vnp_Amount", "10000");
        tamperedAmt.put("vnp_ResponseCode", "00");
        tamperedAmt.put("vnp_TmnCode", TMN_CODE);
        tamperedAmt.put("vnp_TransactionStatus", "00");
        tamperedAmt.put("vnp_TxnRef", "101_1700000");
        tamperedAmt.put("vnp_SecureHash", vnPayService.hmacSHA512(HASH_SECRET, vnPayService.buildHashData(tamperedAmt)));

        assertThat(vnPayService.handleCallback(tamperedAmt).rspCode()).isEqualTo("04");
        assertThat(s.getStatus()).isEqualTo(ShipmentStatus.WAITING_PAYMENT);

        // 2. Valid amount + valid signature -> PENDING + notification published
        Map<String, String> valid = new TreeMap<>();
        valid.put("vnp_Amount", "3500000");
        valid.put("vnp_ResponseCode", "00");
        valid.put("vnp_TmnCode", TMN_CODE);
        valid.put("vnp_TransactionNo", "VNP123456");
        valid.put("vnp_TransactionStatus", "00");
        valid.put("vnp_TxnRef", "101_1700000");
        valid.put("vnp_SecureHash", vnPayService.hmacSHA512(HASH_SECRET, vnPayService.buildHashData(valid)));

        VnPayService.PaymentCallbackResult ok = vnPayService.handleCallback(valid);
        assertThat(ok.success()).isTrue();
        assertThat(ok.rspCode()).isEqualTo("00");
        assertThat(s.getStatus()).isEqualTo(ShipmentStatus.PENDING);
        assertThat(s.getTransactionNo()).isEqualTo("VNP123456");
        verify(eventPublisher).publishNotification(isNull(), eq("ALL_DRIVERS"), anyString(), anyString());
    }
}

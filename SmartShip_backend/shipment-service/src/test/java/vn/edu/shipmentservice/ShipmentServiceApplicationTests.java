package vn.edu.shipmentservice;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.shipmentservice.client.AuthServiceClient;
import vn.edu.shipmentservice.client.RoutingServiceClient;
import vn.edu.shipmentservice.dto.ShipmentRequestDTO;
import vn.edu.shipmentservice.dto.ShipmentResponseDTO;
import vn.edu.shipmentservice.entity.Shipment;
import vn.edu.shipmentservice.entity.ShipmentStatus;
import vn.edu.shipmentservice.entity.Voucher;
import vn.edu.shipmentservice.repository.ShipmentRepository;
import vn.edu.shipmentservice.repository.VoucherRepository;
import vn.edu.shipmentservice.service.GcsStorageService;
import vn.edu.shipmentservice.service.ShipmentEventPublisher;
import vn.edu.shipmentservice.service.WalletService;
import vn.edu.shipmentservice.service.impl.ShipmentServiceImpl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ShipmentServiceApplicationTests {

    @Mock private ShipmentRepository shipmentRepository;
    @Mock private VoucherRepository voucherRepository;
    @Mock private RoutingServiceClient routingServiceClient;
    @Mock private GcsStorageService gcsStorageService;
    @Mock private WalletService walletService;
    @Mock private AuthServiceClient authServiceClient;
    @Mock private ShipmentEventPublisher eventPublisher;

    private ShipmentServiceImpl shipmentService;

    @BeforeEach
    void setUp() {
        shipmentService = new ShipmentServiceImpl(
                shipmentRepository, voucherRepository, routingServiceClient,
                gcsStorageService, walletService, authServiceClient, eventPublisher);
    }

    @Test
    void stateMachine_shouldBlockBackwardWalletFarmingTransitions() {
        assertThatCode(() -> ShipmentServiceImpl.validateStatusTransition(ShipmentStatus.PICKED_UP, ShipmentStatus.AT_WAREHOUSE))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> ShipmentServiceImpl.validateStatusTransition(ShipmentStatus.AT_WAREHOUSE, ShipmentStatus.PICKED_UP))
                .isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> ShipmentServiceImpl.validateStatusTransition(ShipmentStatus.DELIVERED, ShipmentStatus.AT_WAREHOUSE))
                .isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> ShipmentServiceImpl.validateStatusTransition(ShipmentStatus.CANCELLED, ShipmentStatus.ACCEPTED))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void createShipment_withoutImages_shouldNotThrowNpeAndShouldRedeemValidVoucherAtomically() {
        ShipmentRequestDTO req = new ShipmentRequestDTO();
        req.setPickupAddress("123 Le Loi");
        req.setDeliveryAddress("456 Nguyen Hue");
        req.setPickupLongitude(106.7);
        req.setPickupLatitude(10.77);
        req.setDeliveryLongitude(106.71);
        req.setDeliveryLatitude(10.78);
        req.setPackageDescription("Books");
        req.setPackageValue(new BigDecimal("200000"));
        req.setVehicleType("MOTORBIKE");

        Voucher v = new Voucher();
        v.setCode("SAVE10K");
        v.setDiscountAmount(new BigDecimal("10000"));
        v.setUsageLimit(5);
        v.setUsedCount(0);
        v.setIsActive(true);
        v.setValidUntil(LocalDateTime.now().plusDays(1));

        when(routingServiceClient.getEstimate(anyDouble(), anyDouble(), anyDouble(), anyDouble(), eq("MOTORBIKE")))
                .thenReturn(new RoutingServiceClient.RouteEstimateDTO(3.0, 10.0, new BigDecimal("42000")));
        when(voucherRepository.findByCode("SAVE10K")).thenReturn(Optional.of(v));
        when(voucherRepository.redeemVoucherAtomically(eq("SAVE10K"), any())).thenReturn(1);
        when(shipmentRepository.save(any(Shipment.class))).thenAnswer(inv -> {
            Shipment s = inv.getArgument(0);
            s.setId(500L);
            return s;
        });
        when(authServiceClient.getUsersBatch(any())).thenReturn(Map.of());

        ShipmentResponseDTO dto = shipmentService.createShipment(10L, req, null, "SAVE10K");

        assertThat(dto.getId()).isEqualTo(500L);
        assertThat(dto.getShippingCost()).isEqualByComparingTo("32000");
        assertThat(dto.getImageUrls()).isEmpty();
    }

    @Test
    void createShipment_shouldRejectExpiredOrExhaustedVoucher() {
        ShipmentRequestDTO req = new ShipmentRequestDTO();
        req.setPickupAddress("A");
        req.setDeliveryAddress("B");
        req.setPickupLongitude(106.7);
        req.setPickupLatitude(10.77);
        req.setDeliveryLongitude(106.71);
        req.setDeliveryLatitude(10.78);
        req.setPackageDescription("Box");
        req.setPackageValue(BigDecimal.TEN);
        req.setVehicleType("MOTORBIKE");

        Voucher expired = new Voucher();
        expired.setCode("EXPIRED");
        expired.setDiscountAmount(new BigDecimal("10000"));

        when(routingServiceClient.getEstimate(anyDouble(), anyDouble(), anyDouble(), anyDouble(), eq("MOTORBIKE")))
                .thenReturn(new RoutingServiceClient.RouteEstimateDTO(2.0, 8.0, new BigDecimal("30000")));
        when(voucherRepository.findByCode("EXPIRED")).thenReturn(Optional.of(expired));
        when(voucherRepository.redeemVoucherAtomically(eq("EXPIRED"), any())).thenReturn(0);

        assertThatThrownBy(() -> shipmentService.createShipment(10L, req, null, "EXPIRED"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("hết hạn");
    }

    @Test
    void autoRepublishStuckOrders_shouldSetRepublishedAtInsteadOfUnupdatableCreatedAt() {
        Shipment stuck = Shipment.builder().id(1L).status(ShipmentStatus.PENDING).build();
        when(shipmentRepository.findStuckPendingShipments(any())).thenReturn(List.of(stuck));

        int count = shipmentService.republishAllStuckOrders();

        assertThat(count).isEqualTo(1);
        assertThat(stuck.getRepublishedAt()).isNotNull();
        verify(shipmentRepository).saveAll(List.of(stuck));
    }
}

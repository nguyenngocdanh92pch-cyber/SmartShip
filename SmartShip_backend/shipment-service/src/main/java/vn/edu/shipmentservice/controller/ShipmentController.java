package vn.edu.shipmentservice.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.shipmentservice.dto.*;
import vn.edu.shipmentservice.entity.DriverWallet;
import vn.edu.shipmentservice.entity.ShipmentStatus;
import vn.edu.shipmentservice.repository.DriverWalletRepository;
import vn.edu.shipmentservice.repository.WalletTransactionRepository;
import vn.edu.shipmentservice.security.SmartShipPrincipal;
import vn.edu.shipmentservice.service.EarningService;
import vn.edu.shipmentservice.service.ShipmentService;
import vn.edu.shipmentservice.service.WalletService;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Validated
@RestController
@RequestMapping("/shipments")
@RequiredArgsConstructor
public class ShipmentController {

    private final ShipmentService shipmentService;
    private final EarningService earningService;
    private final DriverWalletRepository walletRepository;
    private final WalletTransactionRepository transactionRepository;
    private final WalletService walletService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('SENDER')")
    public ResponseEntity<ShipmentResponseDTO> createShipment(
            @AuthenticationPrincipal SmartShipPrincipal principal,
            @ParameterObject @Valid @ModelAttribute ShipmentRequestDTO request,
            @RequestPart(value = "images", required = false) List<MultipartFile> imageFiles) {
        ShipmentResponseDTO response = shipmentService.createShipment(
                principal.userId(), request, imageFiles, request.getVoucherCode());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/history")
    @PreAuthorize("hasRole('SENDER')")
    public ResponseEntity<List<ShipmentResponseDTO>> getHistory(
            @AuthenticationPrincipal SmartShipPrincipal principal) {
        return ResponseEntity.ok(shipmentService.getHistoryBySender(principal.userId()));
    }

    @GetMapping("/sender/{senderId}")
    @PreAuthorize("hasAnyRole('SENDER','ADMIN')")
    public ResponseEntity<List<ShipmentResponseDTO>> getShipmentsBySender(
            @AuthenticationPrincipal SmartShipPrincipal principal,
            @PathVariable Long senderId) {
        if (!principal.isAdmin() && !principal.userId().equals(senderId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem đơn hàng của người khác");
        }
        return ResponseEntity.ok(shipmentService.getHistoryBySender(senderId));
    }

    @GetMapping("/sender/{senderId}/latest")
    @PreAuthorize("hasAnyRole('SENDER','ADMIN')")
    public ResponseEntity<ShipmentResponseDTO> getLatestShipmentBySender(
            @AuthenticationPrincipal SmartShipPrincipal principal,
            @PathVariable Long senderId) {
        if (!principal.isAdmin() && !principal.userId().equals(senderId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem đơn hàng của người khác");
        }
        ShipmentResponseDTO latest = shipmentService.getLatestShipmentBySender(senderId);
        return latest != null ? ResponseEntity.ok(latest) : ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}")
    public ResponseEntity<ShipmentResponseDTO> getShipmentDetail(
            @AuthenticationPrincipal SmartShipPrincipal principal,
            @PathVariable Long id) {
        return ResponseEntity.ok(shipmentService.getShipmentDetail(id, principal.userId(), principal.isAdmin()));
    }

    @PostMapping("/{id}/rate")
    @PreAuthorize("hasRole('SENDER')")
    public ResponseEntity<Map<String, String>> rateShipment(
            @AuthenticationPrincipal SmartShipPrincipal principal,
            @PathVariable Long id,
            @RequestParam @Min(1) @Max(5) int rating) {
        shipmentService.rateShipment(id, principal.userId(), rating);
        return ResponseEntity.ok(Map.of("message", "Cảm ơn bạn đã đánh giá tài xế!"));
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('DRIVER','ADMIN')")
    public ResponseEntity<ShipmentResponseDTO> updateStatus(
            @AuthenticationPrincipal SmartShipPrincipal principal,
            @PathVariable Long id,
            @RequestParam ShipmentStatus status) {
        return ResponseEntity.ok(shipmentService.updateShipmentStatus(id, principal.userId(), principal.isAdmin(), status));
    }

    @GetMapping("/available")
    @PreAuthorize("hasAnyRole('DRIVER','ADMIN')")
    public ResponseEntity<List<ShipmentResponseDTO>> getAvailableShipments(
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng) {
        return ResponseEntity.ok(shipmentService.getAvailableShipments(lat, lng));
    }

    @PostMapping("/{id}/accept")
    @PreAuthorize("hasRole('DRIVER')")
    public ResponseEntity<ShipmentResponseDTO> acceptShipment(
            @AuthenticationPrincipal SmartShipPrincipal principal,
            @PathVariable Long id,
            @RequestParam(required = false) String vehicleType,
            @RequestParam(required = false) String licensePlate,
            @RequestParam(required = false) String vehicleBrand,
            @RequestParam(required = false) String vehicleModel,
            @RequestParam(required = false) String vehicleColor) {
        return ResponseEntity.ok(shipmentService.acceptShipment(
                id, principal.userId(), vehicleType, licensePlate, vehicleBrand, vehicleModel, vehicleColor));
    }

    @GetMapping("/driver/{driverId}/accepted")
    @PreAuthorize("hasAnyRole('DRIVER','ADMIN')")
    public ResponseEntity<List<ShipmentResponseDTO>> getAcceptedShipments(
            @AuthenticationPrincipal SmartShipPrincipal principal,
            @PathVariable Long driverId) {
        if (!principal.isAdmin() && !principal.userId().equals(driverId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem đơn hàng của tài xế khác");
        }
        return ResponseEntity.ok(shipmentService.getAcceptedShipmentsByDriver(driverId));
    }

    @GetMapping("/earnings/driver/{driverId}")
    @PreAuthorize("hasAnyRole('DRIVER','ADMIN')")
    public ResponseEntity<EarningDashboardResponse> getDriverEarnings(
            @AuthenticationPrincipal SmartShipPrincipal principal,
            @PathVariable Long driverId,
            @RequestParam(defaultValue = "daily") String period) {
        if (!principal.isAdmin() && !principal.userId().equals(driverId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem thu nhập của tài xế khác");
        }
        return ResponseEntity.ok(earningService.calculateEarnings(driverId, period));
    }

    @PostMapping("/{id}/arrived-pickup")
    @PreAuthorize("hasRole('DRIVER')")
    public ResponseEntity<Map<String, String>> driverArrivedAtPickup(
            @AuthenticationPrincipal SmartShipPrincipal principal,
            @PathVariable Long id) {
        shipmentService.notifyDriverArrivedAtPickup(id, principal.userId());
        return ResponseEntity.ok(Map.of("message", "Đã gửi thông báo đến lấy hàng cho khách!"));
    }

    @PutMapping("/cancel/{id}")
    public ResponseEntity<ShipmentResponseDTO> cancelOrder(
            @AuthenticationPrincipal SmartShipPrincipal principal,
            @PathVariable Long id) {
        return ResponseEntity.ok(shipmentService.cancelShipment(id, principal.userId(), principal.isAdmin()));
    }

    @GetMapping("/list")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Page<ShipmentResponseDTO>> getAllShipments(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return ResponseEntity.ok(shipmentService.getAllShipments(pageable));
    }

    @GetMapping("/admin/dashboard-stats")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> getAdminDashboardStats() {
        return ResponseEntity.ok(shipmentService.getAdminDashboardStats());
    }

    @GetMapping("/analytics")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> getAnalytics() {
        return ResponseEntity.ok(shipmentService.getAnalytics());
    }

    @GetMapping("/live")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> getLiveOperations() {
        return ResponseEntity.ok(shipmentService.getLiveOperations());
    }

    @PutMapping("/republish/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> republishSingleOrder(@PathVariable Long id) {
        shipmentService.republishSingleOrder(id);
        return ResponseEntity.ok(Map.of("message", "Đã phát sóng lại đơn hàng #" + id));
    }

    @PutMapping("/republish-all")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> republishAllStuckOrders() {
        int count = shipmentService.republishAllStuckOrders();
        return ResponseEntity.ok(Map.of("republishedCount", count, "message", "Đã phát sóng lại " + count + " đơn hàng"));
    }

    @GetMapping("/wallet/my-wallet")
    @PreAuthorize("hasRole('DRIVER')")
    public ResponseEntity<WalletResponse> getMyWallet(@AuthenticationPrincipal SmartShipPrincipal principal) {
        Long driverId = principal.userId();
        DriverWallet wallet = walletRepository.findById(driverId)
                .orElse(DriverWallet.builder().driverId(driverId).balance(BigDecimal.ZERO).build());
        List<WalletResponse.WalletTransactionResponse> history = transactionRepository
                .findByDriverIdOrderByCreatedAtDesc(driverId).stream()
                .map(WalletResponse.WalletTransactionResponse::fromEntity)
                .toList();
        return ResponseEntity.ok(WalletResponse.builder()
                .balance(wallet.getBalance())
                .history(history)
                .build());
    }

    @PostMapping("/wallet/withdraw")
    @PreAuthorize("hasRole('DRIVER')")
    public ResponseEntity<Map<String, String>> withdrawMoney(
            @AuthenticationPrincipal SmartShipPrincipal principal,
            @Valid @RequestBody WithdrawRequest request) {
        boolean success = walletService.withdrawMoney(principal.userId(), request.getAmount(), request.getBankInfo());
        if (!success) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Số dư khả dụng trong ví không đủ!");
        }
        return ResponseEntity.ok(Map.of("message", "Yêu cầu rút tiền thành công!"));
    }
}

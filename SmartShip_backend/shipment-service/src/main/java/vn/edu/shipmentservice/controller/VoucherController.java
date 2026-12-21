package vn.edu.shipmentservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.shipmentservice.dto.CreateVoucherRequest;
import vn.edu.shipmentservice.dto.VoucherResponse;
import vn.edu.shipmentservice.entity.Voucher;
import vn.edu.shipmentservice.repository.VoucherRepository;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@RestController
@RequestMapping("/shipments/vouchers")
@RequiredArgsConstructor
public class VoucherController {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final VoucherRepository voucherRepository;

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<VoucherResponse>> getAllVouchers() {
        List<VoucherResponse> vouchers = voucherRepository.findAll(Sort.by(Sort.Direction.DESC, "id")).stream()
                .map(VoucherResponse::fromEntity)
                .toList();
        return ResponseEntity.ok(vouchers);
    }

    @PostMapping("/create")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<VoucherResponse> createVoucher(@Valid @RequestBody CreateVoucherRequest request) {
        String normalizedCode = request.getCode().trim().toUpperCase();
        if (voucherRepository.findByCode(normalizedCode).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Mã voucher này đã tồn tại trên hệ thống");
        }
        Voucher voucher = new Voucher();
        voucher.setCode(normalizedCode);
        voucher.setDiscountAmount(request.getDiscountAmount());
        voucher.setUsageLimit(request.getUsageLimit());
        voucher.setValidUntil(request.getValidUntil());
        voucher.setUsedCount(0);
        voucher.setIsActive(true);
        return ResponseEntity.status(HttpStatus.CREATED).body(VoucherResponse.fromEntity(voucherRepository.save(voucher)));
    }

    @GetMapping("/validate/{code}")
    @PreAuthorize("hasAnyRole('SENDER','ADMIN')")
    public ResponseEntity<VoucherResponse> validateVoucher(@PathVariable String code) {
        Voucher voucher = voucherRepository.findByCode(code.trim().toUpperCase())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Mã voucher không tồn tại"));

        if (!Boolean.TRUE.equals(voucher.getIsActive())
                || voucher.getValidUntil() == null
                || voucher.getValidUntil().isBefore(LocalDateTime.now(VN_ZONE))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mã voucher đã hết hạn hoặc bị khóa");
        }
        int used = voucher.getUsedCount() != null ? voucher.getUsedCount() : 0;
        if (used >= voucher.getUsageLimit()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mã voucher đã hết lượt sử dụng");
        }
        return ResponseEntity.ok(VoucherResponse.fromEntity(voucher));
    }

    @GetMapping("/available")
    @PreAuthorize("hasAnyRole('SENDER','ADMIN')")
    public ResponseEntity<List<VoucherResponse>> getAvailableVouchers() {
        return ResponseEntity.ok(voucherRepository.findAvailableVouchers().stream()
                .map(VoucherResponse::fromEntity)
                .toList());
    }
}

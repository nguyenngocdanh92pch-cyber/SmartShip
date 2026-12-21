package vn.edu.shipmentservice.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.edu.shipmentservice.dto.PaymentUrlRequest;
import vn.edu.shipmentservice.security.SmartShipPrincipal;
import vn.edu.shipmentservice.service.VnPayService;

import java.util.Map;

@RestController
@RequestMapping("/shipments/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final VnPayService vnPayService;

    @PostMapping("/create-url")
    @PreAuthorize("hasRole('SENDER')")
    public ResponseEntity<Map<String, String>> createPaymentUrl(
            @AuthenticationPrincipal SmartShipPrincipal principal,
            @Valid @RequestBody PaymentUrlRequest request,
            HttpServletRequest servletRequest) {
        String forwarded = servletRequest.getHeader("X-Forwarded-For");
        String clientIp = (forwarded != null && !forwarded.isBlank())
                ? forwarded.split(",")[0].trim()
                : servletRequest.getRemoteAddr();

        String paymentUrl = vnPayService.createPaymentUrl(request.getShipmentId(), principal.userId(), clientIp);
        return ResponseEntity.ok(Map.of("paymentUrl", paymentUrl));
    }

    @GetMapping("/vnpay-return")
    public ResponseEntity<Map<String, Object>> vnpayReturn(@RequestParam Map<String, String> params) {
        VnPayService.PaymentCallbackResult result = vnPayService.handleCallback(params);
        if (result.success()) {
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "code", result.rspCode(),
                    "message", result.message()));
        }
        return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "code", result.rspCode(),
                "message", result.message()));
    }

    @PostMapping("/vnpay-ipn")
    public ResponseEntity<Map<String, String>> vnpayIpn(@RequestParam Map<String, String> params) {
        VnPayService.PaymentCallbackResult result = vnPayService.handleCallback(params);
        return ResponseEntity.ok(Map.of(
                "RspCode", result.rspCode(),
                "Message", result.message()));
    }
}

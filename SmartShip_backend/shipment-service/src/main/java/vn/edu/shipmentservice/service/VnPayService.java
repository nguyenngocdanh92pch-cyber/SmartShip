package vn.edu.shipmentservice.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.shipmentservice.entity.Shipment;
import vn.edu.shipmentservice.entity.ShipmentStatus;
import vn.edu.shipmentservice.repository.ShipmentRepository;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Slf4j
@Service
public class VnPayService {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter VNPAY_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final String tmnCode;
    private final String hashSecret;
    private final String payUrl;
    private final String returnUrl;
    private final ShipmentRepository shipmentRepository;
    private final ShipmentEventPublisher eventPublisher;

    public VnPayService(
            @Value("${vnpay.tmnCode}") String tmnCode,
            @Value("${vnpay.hashSecret}") String hashSecret,
            @Value("${vnpay.payUrl}") String payUrl,
            @Value("${vnpay.returnUrl}") String returnUrl,
            ShipmentRepository shipmentRepository,
            ShipmentEventPublisher eventPublisher) {
        this.tmnCode = tmnCode;
        this.hashSecret = hashSecret;
        this.payUrl = payUrl;
        this.returnUrl = returnUrl;
        this.shipmentRepository = shipmentRepository;
        this.eventPublisher = eventPublisher;
    }

    public String createPaymentUrl(Long shipmentId, Long requesterId, String clientIp) {
        Shipment shipment = shipmentRepository.findById(shipmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng"));

        if (!shipment.getSenderId().equals(requesterId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền thanh toán đơn hàng này");
        }
        if (shipment.getStatus() != ShipmentStatus.WAITING_PAYMENT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Đơn hàng không ở trạng thái chờ thanh toán");
        }
        if (shipment.getShippingCost() == null || shipment.getShippingCost().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Số tiền thanh toán không hợp lệ");
        }

        long amountInVnPay = shipment.getShippingCost().multiply(BigDecimal.valueOf(100)).longValueExact();
        ZonedDateTime now = ZonedDateTime.now(VN_ZONE);

        Map<String, String> params = new TreeMap<>();
        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", tmnCode);
        params.put("vnp_Amount", String.valueOf(amountInVnPay));
        params.put("vnp_CurrCode", "VND");
        params.put("vnp_TxnRef", shipmentId + "_" + System.currentTimeMillis());
        params.put("vnp_OrderInfo", "Thanh toan don hang " + shipmentId);
        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale", "vn");
        params.put("vnp_ReturnUrl", returnUrl);
        params.put("vnp_IpAddr", (clientIp != null && !clientIp.isBlank()) ? clientIp : "127.0.0.1");
        params.put("vnp_CreateDate", now.format(VNPAY_DATE_FMT));
        params.put("vnp_ExpireDate", now.plusMinutes(15).format(VNPAY_DATE_FMT));

        String hashData = buildHashData(params);
        String queryString = buildQueryString(params);
        String secureHash = hmacSHA512(hashSecret, hashData);

        return payUrl + "?" + queryString + "&vnp_SecureHash=" + secureHash;
    }

    @Transactional
    public PaymentCallbackResult handleCallback(Map<String, String> params) {
        if (params == null || params.isEmpty()) {
            return new PaymentCallbackResult(false, "99", "Thiếu tham số thanh toán");
        }

        String providedHash = params.get("vnp_SecureHash");
        if (providedHash == null || providedHash.isBlank()) {
            log.warn("VNPay callback rejected: missing vnp_SecureHash");
            return new PaymentCallbackResult(false, "97", "Thiếu chữ ký xác thực");
        }

        Map<String, String> sortedFields = new TreeMap<>();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            String key = entry.getKey();
            if ("vnp_SecureHash".equals(key) || "vnp_SecureHashType".equals(key)) {
                continue;
            }
            if (entry.getValue() != null && !entry.getValue().isBlank()) {
                sortedFields.put(key, entry.getValue());
            }
        }

        String expectedHash = hmacSHA512(hashSecret, buildHashData(sortedFields));
        if (!MessageDigest.isEqual(
                expectedHash.toLowerCase().getBytes(StandardCharsets.UTF_8),
                providedHash.toLowerCase().getBytes(StandardCharsets.UTF_8))) {
            log.warn("VNPay callback rejected: invalid HMAC signature");
            return new PaymentCallbackResult(false, "97", "Chữ ký thanh toán không hợp lệ");
        }

        if (!tmnCode.equals(params.get("vnp_TmnCode"))) {
            return new PaymentCallbackResult(false, "97", "Mã đơn vị thanh toán không khớp");
        }

        String responseCode = params.get("vnp_ResponseCode");
        String txnStatus = params.get("vnp_TransactionStatus");
        if (!"00".equals(responseCode) || (txnStatus != null && !"00".equals(txnStatus))) {
            return new PaymentCallbackResult(false, "00", "Thanh toán thất bại từ cổng VNPay");
        }

        Long shipmentId = parseShipmentId(params.get("vnp_TxnRef"));
        if (shipmentId == null) {
            return new PaymentCallbackResult(false, "01", "Mã đơn hàng không hợp lệ");
        }

        Shipment shipment = shipmentRepository.findByIdForUpdate(shipmentId).orElse(null);
        if (shipment == null) {
            return new PaymentCallbackResult(false, "01", "Không tìm thấy đơn hàng");
        }

        long expectedAmount = shipment.getShippingCost().multiply(BigDecimal.valueOf(100)).longValueExact();
        long paidAmount;
        try {
            paidAmount = Long.parseLong(params.getOrDefault("vnp_Amount", "-1"));
        } catch (NumberFormatException ex) {
            return new PaymentCallbackResult(false, "04", "Số tiền thanh toán không hợp lệ");
        }
        if (paidAmount != expectedAmount) {
            log.warn("VNPay amount mismatch for shipmentId={}: expected={} actual={}", shipmentId, expectedAmount, paidAmount);
            return new PaymentCallbackResult(false, "04", "Số tiền thanh toán không khớp");
        }

        if (shipment.getStatus() != ShipmentStatus.WAITING_PAYMENT) {
            return new PaymentCallbackResult(true, "02", "Đơn hàng đã được xác nhận trước đó");
        }

        shipment.setStatus(ShipmentStatus.PENDING);
        shipment.setPaidAt(LocalDateTime.now(VN_ZONE));
        shipment.setTransactionNo(params.get("vnp_TransactionNo"));
        shipmentRepository.save(shipment);

        eventPublisher.publishNotification(
                null,
                "ALL_DRIVERS",
                "Có đơn hàng mới!",
                "Khách hàng vừa lên đơn SH-" + shipment.getId() + " và đã thanh toán. Nhận đơn ngay!");

        return new PaymentCallbackResult(true, "00", "Thanh toán thành công! Đã lên đơn tìm tài xế.");
    }

    private Long parseShipmentId(String txnRef) {
        if (txnRef == null || !txnRef.contains("_")) {
            return null;
        }
        try {
            return Long.parseLong(txnRef.split("_")[0]);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    public String buildHashData(Map<String, String> sortedParams) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : sortedParams.entrySet()) {
            if (sb.length() > 0) {
                sb.append('&');
            }
            sb.append(entry.getKey())
                    .append('=')
                    .append(URLEncoder.encode(entry.getValue(), StandardCharsets.US_ASCII));
        }
        return sb.toString();
    }

    private String buildQueryString(Map<String, String> sortedParams) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : sortedParams.entrySet()) {
            if (sb.length() > 0) {
                sb.append('&');
            }
            sb.append(URLEncoder.encode(entry.getKey(), StandardCharsets.US_ASCII))
                    .append('=')
                    .append(URLEncoder.encode(entry.getValue(), StandardCharsets.US_ASCII));
        }
        return sb.toString();
    }

    public String hmacSHA512(String key, String data) {
        try {
            Mac hmac512 = Mac.getInstance("HmacSHA512");
            hmac512.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            byte[] result = hmac512.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(2 * result.length);
            for (byte b : result) {
                sb.append(String.format("%02x", b & 0xff));
            }
            return sb.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to compute HMAC-SHA512", ex);
        }
    }

    public record PaymentCallbackResult(boolean success, String rspCode, String message) {
    }
}

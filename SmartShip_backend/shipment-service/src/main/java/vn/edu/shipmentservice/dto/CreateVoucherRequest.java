package vn.edu.shipmentservice.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class CreateVoucherRequest {

    @NotBlank(message = "Mã voucher không được để trống")
    @Pattern(regexp = "^[A-Z0-9_-]{3,30}$", message = "Mã voucher gồm 3-30 ký tự in hoa, số, gạch dưới hoặc gạch ngang")
    private String code;

    @NotNull(message = "Số tiền giảm không được để trống")
    @DecimalMin(value = "1000.0", message = "Số tiền giảm tối thiểu 1.000đ")
    @DecimalMax(value = "5000000.0", message = "Số tiền giảm không hợp lệ")
    private BigDecimal discountAmount;

    @NotNull(message = "Giới hạn lượt dùng không được để trống")
    @Min(value = 1, message = "Giới hạn lượt dùng phải >= 1")
    @Max(value = 1000000, message = "Giới hạn lượt dùng quá lớn")
    private Integer usageLimit;

    @NotNull(message = "Ngày hết hạn không được để trống")
    @Future(message = "Ngày hết hạn phải ở tương lai")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime validUntil;
}

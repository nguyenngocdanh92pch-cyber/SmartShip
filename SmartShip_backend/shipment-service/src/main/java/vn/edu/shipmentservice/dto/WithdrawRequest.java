package vn.edu.shipmentservice.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class WithdrawRequest {

    @NotNull(message = "Số tiền rút không được để trống")
    @DecimalMin(value = "50000", message = "Số tiền rút tối thiểu là 50.000đ")
    @DecimalMax(value = "100000000", message = "Số tiền rút vượt hạn mức giao dịch")
    @Digits(integer = 10, fraction = 0, message = "Số tiền rút phải là số nguyên VND")
    private BigDecimal amount;

    @NotBlank(message = "Thông tin ngân hàng không được để trống")
    @Size(min = 5, max = 255, message = "Thông tin ngân hàng phải từ 5 đến 255 ký tự")
    private String bankInfo;
}

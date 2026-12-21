package vn.edu.shipmentservice.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ShipmentRequestDTO {

    @NotBlank(message = "Địa chỉ lấy hàng không được để trống")
    @Size(max = 300, message = "Địa chỉ lấy hàng tối đa 300 ký tự")
    private String pickupAddress;

    @NotBlank(message = "Địa chỉ giao hàng không được để trống")
    @Size(max = 300, message = "Địa chỉ giao hàng tối đa 300 ký tự")
    private String deliveryAddress;

    @NotNull(message = "Kinh độ điểm lấy hàng không được để trống")
    @DecimalMin(value = "-180.0", message = "Kinh độ không hợp lệ")
    @DecimalMax(value = "180.0", message = "Kinh độ không hợp lệ")
    private Double pickupLongitude;

    @NotNull(message = "Vĩ độ điểm lấy hàng không được để trống")
    @DecimalMin(value = "-90.0", message = "Vĩ độ không hợp lệ")
    @DecimalMax(value = "90.0", message = "Vĩ độ không hợp lệ")
    private Double pickupLatitude;

    @NotNull(message = "Kinh độ điểm giao hàng không được để trống")
    @DecimalMin(value = "-180.0", message = "Kinh độ không hợp lệ")
    @DecimalMax(value = "180.0", message = "Kinh độ không hợp lệ")
    private Double deliveryLongitude;

    @NotNull(message = "Vĩ độ điểm giao hàng không được để trống")
    @DecimalMin(value = "-90.0", message = "Vĩ độ không hợp lệ")
    @DecimalMax(value = "90.0", message = "Vĩ độ không hợp lệ")
    private Double deliveryLatitude;

    @NotBlank(message = "Mô tả kiện hàng không được để trống")
    @Size(max = 500, message = "Mô tả kiện hàng tối đa 500 ký tự")
    private String packageDescription;

    @NotNull(message = "Giá trị kiện hàng không được để trống")
    @DecimalMin(value = "0.0", message = "Giá trị kiện hàng không được âm")
    @DecimalMax(value = "1000000000.0", message = "Giá trị kiện hàng vượt giới hạn")
    private BigDecimal packageValue;

    @NotBlank(message = "Loại xe không được để trống")
    @Pattern(regexp = "^(MOTORBIKE|VAN|TRUCK|BIKE|CAR)$", flags = Pattern.Flag.CASE_INSENSITIVE, message = "Loại xe không hợp lệ")
    private String vehicleType;

    @Size(max = 30, message = "Mã voucher tối đa 30 ký tự")
    private String voucherCode;
}

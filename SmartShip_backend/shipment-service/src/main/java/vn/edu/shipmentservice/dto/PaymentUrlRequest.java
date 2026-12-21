package vn.edu.shipmentservice.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
public class PaymentUrlRequest {

    @NotNull(message = "shipmentId không được để trống")
    @Positive(message = "shipmentId không hợp lệ")
    private Long shipmentId;
}

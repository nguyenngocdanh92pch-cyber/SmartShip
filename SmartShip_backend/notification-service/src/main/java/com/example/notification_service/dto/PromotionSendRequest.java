package com.example.notification_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class PromotionSendRequest {

    @NotBlank(message = "Tiêu đề chiến dịch không được để trống")
    @Size(max = 150, message = "Tiêu đề không quá 150 ký tự")
    private String title;

    @NotBlank(message = "Nội dung chiến dịch không được để trống")
    @Size(max = 1000, message = "Nội dung không quá 1000 ký tự")
    private String body;

    @NotBlank(message = "Đối tượng nhận không được để trống")
    @Pattern(regexp = "^(ALL_SENDERS|ALL_DRIVERS|DIAMOND_SENDERS)$",
            message = "Đối tượng nhận chỉ chấp nhận ALL_SENDERS, ALL_DRIVERS hoặc DIAMOND_SENDERS")
    private String target;
}

package com.example.notification_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationRequest {

    @Size(max = 512, message = "Token thiết bị không hợp lệ")
    private String targetToken;

    @Pattern(regexp = "^[A-Za-z0-9_.-]{1,100}$", message = "Tên topic không hợp lệ")
    private String topic;

    @NotBlank(message = "Tiêu đề thông báo không được để trống")
    @Size(max = 150, message = "Tiêu đề không quá 150 ký tự")
    private String title;

    @NotBlank(message = "Nội dung thông báo không được để trống")
    @Size(max = 1000, message = "Nội dung không quá 1000 ký tự")
    private String body;

    private Long userId;
}

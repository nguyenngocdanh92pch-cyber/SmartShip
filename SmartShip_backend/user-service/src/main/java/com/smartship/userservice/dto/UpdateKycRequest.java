package com.smartship.userservice.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;
import org.hibernate.validator.constraints.URL;

@Data
public class UpdateKycRequest {

    @URL(protocol = "https", message = "URL ảnh CCCD mặt trước phải là liên kết https hợp lệ")
    @Size(max = 500, message = "URL ảnh CCCD mặt trước quá dài")
    private String idCardImageUrl;

    @URL(protocol = "https", message = "URL ảnh CCCD mặt sau phải là liên kết https hợp lệ")
    @Size(max = 500, message = "URL ảnh CCCD mặt sau quá dài")
    private String idCardBackUrl;

    @URL(protocol = "https", message = "URL ảnh bằng lái xe phải là liên kết https hợp lệ")
    @Size(max = 500, message = "URL ảnh bằng lái xe quá dài")
    private String driverLicenseUrl;

    @URL(protocol = "https", message = "URL ảnh đăng ký xe phải là liên kết https hợp lệ")
    @Size(max = 500, message = "URL ảnh đăng ký xe quá dài")
    private String vehicleRegUrl;

    @Size(max = 1000, message = "Thông tin phương tiện không quá 1000 ký tự")
    private String vehicleInfo;
}

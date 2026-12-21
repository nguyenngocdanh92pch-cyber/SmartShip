package com.smartship.userservice.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.hibernate.validator.constraints.URL;

@Data
public class UpdateProfileRequest {

    @Size(min = 2, max = 100, message = "Họ tên phải từ 2 đến 100 ký tự")
    private String fullName;

    @Pattern(regexp = "^0[35789][0-9]{8}$", message = "Số điện thoại không đúng định dạng")
    private String phone;

    @Size(max = 255, message = "Địa chỉ mặc định không quá 255 ký tự")
    private String defaultAddress;

    @URL(protocol = "https", message = "Avatar URL phải là liên kết https hợp lệ")
    private String avatarUrl;

    @Size(max = 1000, message = "Thông tin phương tiện không quá 1000 ký tự")
    private String vehicleInfo;
}

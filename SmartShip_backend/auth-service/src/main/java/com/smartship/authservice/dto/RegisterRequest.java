package com.smartship.authservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.hibernate.validator.constraints.URL;

@Data
public class RegisterRequest {

    @NotBlank(message = "Số điện thoại không được để trống")
    @Pattern(regexp = "^0[35789][0-9]{8}$", message = "Số điện thoại phải gồm 10 chữ số, bắt đầu bằng 03, 05, 07, 08 hoặc 09")
    private String phoneNumber;

    @NotBlank(message = "Mật khẩu không được để trống")
    @Size(min = 8, max = 64, message = "Mật khẩu phải có độ dài từ 8 đến 64 ký tự")
    private String password;

    @NotBlank(message = "Họ và tên không được để trống")
    @Size(min = 2, max = 100, message = "Họ và tên phải từ 2 đến 100 ký tự")
    private String fullName;

    @NotBlank(message = "Vai trò không được để trống")
    @Pattern(regexp = "^(SENDER|DRIVER)$", flags = Pattern.Flag.CASE_INSENSITIVE, message = "Vai trò đăng ký chỉ chấp nhận SENDER hoặc DRIVER")
    private String role;

    @Size(max = 500, message = "Thông tin phương tiện không được vượt quá 500 ký tự")
    private String vehicleInfo;

    @URL(protocol = "https", message = "Đường dẫn ảnh CCCD phải là URL https hợp lệ")
    private String cccdUrl;

    @URL(protocol = "https", message = "Đường dẫn ảnh giấy phép lái xe phải là URL https hợp lệ")
    private String licenseUrl;
}

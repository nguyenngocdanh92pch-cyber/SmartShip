package com.smartship.authservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class UserAuthResponse {
    private Long userId;
    private String fullName;
    private String phoneNumber;
    private String role;

    public UserAuthResponse(Long userId, String fullName) {
        this.userId = userId;
        this.fullName = fullName;
    }
}

package com.smartship.userservice.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RejectDriverRequest {

    @Size(max = 500, message = "Lý do từ chối không được vượt quá 500 ký tự")
    private String reason;
}

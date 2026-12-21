package com.smartship.userservice.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TierConfigRequest {

    @NotBlank(message = "Tên hạng không được để trống")
    @Pattern(regexp = "^(BRONZE|SILVER|GOLD|PLATINUM|DIAMOND)$", flags = Pattern.Flag.CASE_INSENSITIVE, message = "Tên hạng không hợp lệ")
    private String tierName;

    @NotNull(message = "Điểm tối thiểu không được để trống")
    @Min(value = 0, message = "Điểm tối thiểu không được âm")
    private Integer minPoints;
}

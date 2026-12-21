package com.smartship.location_service.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class LocationUpdateRequest {

    @NotNull(message = "Vĩ độ không được để trống")
    @DecimalMin(value = "-90.0", message = "Vĩ độ phải nằm trong [-90, 90]")
    @DecimalMax(value = "90.0", message = "Vĩ độ phải nằm trong [-90, 90]")
    private Double latitude;

    @NotNull(message = "Kinh độ không được để trống")
    @DecimalMin(value = "-180.0", message = "Kinh độ phải nằm trong [-180, 180]")
    @DecimalMax(value = "180.0", message = "Kinh độ phải nằm trong [-180, 180]")
    private Double longitude;
}

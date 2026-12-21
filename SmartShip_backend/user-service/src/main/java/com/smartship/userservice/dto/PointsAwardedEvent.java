package com.smartship.userservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PointsAwardedEvent implements Serializable {
    private String eventId;
    private Long userId;
    private int points;
    private boolean incrementOrderCount;
}

package com.smartship.location_service.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "driver_locations")
@CompoundIndex(name = "idx_driver_timestamp", def = "{'driverId': 1, 'timestamp': -1}")
public class LocationRecord {

    @Id
    private String id;

    private String driverId;

    private double latitude;

    private double longitude;

    @Indexed(name = "idx_location_ttl_7d", expireAfter = "7d")
    private Instant timestamp;
}

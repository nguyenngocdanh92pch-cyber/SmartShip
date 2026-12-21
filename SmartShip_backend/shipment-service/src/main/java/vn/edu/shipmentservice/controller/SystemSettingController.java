package vn.edu.shipmentservice.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.shipmentservice.entity.SystemSetting;
import vn.edu.shipmentservice.repository.SystemSettingRepository;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@RestController
@RequiredArgsConstructor
@RequestMapping("/shipments/settings")
@PreAuthorize("hasRole('ADMIN')")
public class SystemSettingController {

    private static final Set<String> ALLOWED_SETTING_KEYS = Set.of(
            "base_fare", "min_fare", "price_per_km", "peak_hour_surcharge", "holiday_surcharge",
            "vehicle_motorbike", "vehicle_bike", "vehicle_van", "vehicle_truck", "vehicle_car"
    );

    private final SystemSettingRepository settingRepository;

    @GetMapping
    public ResponseEntity<Map<String, String>> getAllSettings() {
        Map<String, String> settings = new LinkedHashMap<>();
        for (SystemSetting s : settingRepository.findAll()) {
            if (s.getKey() != null) {
                settings.put(s.getKey(), s.getValue() != null ? s.getValue() : "");
            }
        }
        return ResponseEntity.ok(settings);
    }

    @PostMapping
    public ResponseEntity<Map<String, String>> saveSettings(@RequestBody Map<String, String> newSettings) {
        if (newSettings == null || newSettings.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Danh sách cấu hình không được trống");
        }
        for (Map.Entry<String, String> entry : newSettings.entrySet()) {
            String key = entry.getKey() != null ? entry.getKey().trim().toLowerCase() : "";
            String value = entry.getValue() != null ? entry.getValue().trim() : "";
            if (!ALLOWED_SETTING_KEYS.contains(key)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Khóa cấu hình không hợp lệ: " + key);
            }
            if (value.isEmpty() || value.length() > 100) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Giá trị cấu hình không hợp lệ cho khóa: " + key);
            }
            SystemSetting setting = settingRepository.findById(key).orElseGet(SystemSetting::new);
            setting.setKey(key);
            setting.setValue(value);
            settingRepository.save(setting);
        }
        return ResponseEntity.ok(Map.of("message", "Đã lưu cấu hình hệ thống thành công!"));
    }

    @GetMapping("/{key}")
    public ResponseEntity<String> getSettingValue(@PathVariable String key) {
        return settingRepository.findById(key.trim().toLowerCase())
                .map(setting -> ResponseEntity.ok(setting.getValue()))
                .orElse(ResponseEntity.notFound().build());
    }
}

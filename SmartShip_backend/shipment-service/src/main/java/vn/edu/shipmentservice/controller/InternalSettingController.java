package vn.edu.shipmentservice.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.shipmentservice.entity.SystemSetting;
import vn.edu.shipmentservice.repository.SystemSettingRepository;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/internal/shipments/settings")
@PreAuthorize("hasRole('INTERNAL')")
public class InternalSettingController {

    private final SystemSettingRepository settingRepository;

    @GetMapping
    public ResponseEntity<Map<String, String>> getAllSettingsInternal() {
        Map<String, String> settings = new LinkedHashMap<>();
        for (SystemSetting s : settingRepository.findAll()) {
            if (s.getKey() != null && s.getValue() != null) {
                settings.put(s.getKey(), s.getValue());
            }
        }
        return ResponseEntity.ok(settings);
    }
}

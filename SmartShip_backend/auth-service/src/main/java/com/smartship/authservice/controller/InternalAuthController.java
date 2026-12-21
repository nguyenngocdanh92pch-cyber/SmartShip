package com.smartship.authservice.controller;

import com.smartship.authservice.dto.UserAuthResponse;
import com.smartship.authservice.repository.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/internal/auth/users")
@PreAuthorize("hasRole('INTERNAL')")
public class InternalAuthController {

    private final UserRepository userRepository;

    public InternalAuthController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserAuthResponse> getUserProfile(@PathVariable("id") Long id) {
        return userRepository.findById(id)
                .map(u -> ResponseEntity.ok(new UserAuthResponse(u.getId(), u.getFullName(), u.getPhoneNumber(), u.getRole().name())))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/batch")
    public ResponseEntity<Map<Long, UserAuthResponse>> getUsersBatch(@RequestParam("ids") List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return ResponseEntity.ok(Map.of());
        }
        List<Long> limitedIds = ids.stream().distinct().limit(200).toList();
        Map<Long, UserAuthResponse> result = userRepository.findAllByIdIn(limitedIds).stream()
                .collect(Collectors.toMap(
                        u -> u.getId(),
                        u -> new UserAuthResponse(u.getId(), u.getFullName(), u.getPhoneNumber(), u.getRole().name())));
        return ResponseEntity.ok(result);
    }
}

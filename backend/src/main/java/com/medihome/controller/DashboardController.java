package com.medihome.controller;

import com.medihome.dto.AuthDtos;
import com.medihome.dto.CustomerFeatureDtos;
import com.medihome.security.MediHomeUserDetails;
import com.medihome.service.DashboardService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping
    public ResponseEntity<CustomerFeatureDtos.DashboardResponse> getDashboard(
            @AuthenticationPrincipal MediHomeUserDetails principal
    ) {
        return ResponseEntity.ok(dashboardService.getDashboard(principal.getId()));
    }

    @PutMapping(value = "/profile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> updateProfile(
            @AuthenticationPrincipal MediHomeUserDetails principal,
            @RequestParam(required = false) String profileName,
            @RequestParam(required = false) String profileEmail,
            @RequestParam(required = false) String profilePhone,
            @RequestParam(required = false) String profileAddress,
            @RequestParam(required = false) MultipartFile profileImage
    ) {
        AuthDtos.UserSummaryDto user = dashboardService.updateProfile(
                principal.getId(), profileName, profileEmail, profilePhone, profileAddress, profileImage
        );
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Profile updated successfully!",
                "user", user
        ));
    }

    @PutMapping("/password")
    public ResponseEntity<Map<String, Object>> changePassword(
            @AuthenticationPrincipal MediHomeUserDetails principal,
            @Valid @RequestBody CustomerFeatureDtos.ChangePasswordRequest req
    ) {
        dashboardService.changePassword(principal.getId(), req);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Password changed successfully!"
        ));
    }

    @PostMapping("/reorder/{orderId}")
    public ResponseEntity<Map<String, Object>> reorderOrder(
            @AuthenticationPrincipal MediHomeUserDetails principal,
            @PathVariable Long orderId
    ) {
        return ResponseEntity.ok(dashboardService.resolveReorder(principal.getId(), orderId));
    }

    @PostMapping("/reorder/latest")
    public ResponseEntity<Map<String, Object>> reorderLatest(
            @AuthenticationPrincipal MediHomeUserDetails principal
    ) {
        return ResponseEntity.ok(dashboardService.resolveLatestReorder(principal.getId()));
    }
}

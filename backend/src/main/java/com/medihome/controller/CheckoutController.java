package com.medihome.controller;

import com.medihome.dto.CartAndOrderDtos;
import com.medihome.security.MediHomeUserDetails;
import com.medihome.service.CheckoutService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/checkout")
public class CheckoutController {

    private final CheckoutService checkoutService;

    public CheckoutController(CheckoutService checkoutService) {
        this.checkoutService = checkoutService;
    }

    @GetMapping("/preview")
    public ResponseEntity<CartAndOrderDtos.CheckoutPreviewResponse> preview(
            @AuthenticationPrincipal MediHomeUserDetails principal,
            @RequestParam(required = false) Long medicineId,
            @RequestParam(required = false, defaultValue = "1") Integer quantity
    ) {
        return ResponseEntity.ok(checkoutService.preview(principal.getId(), medicineId, quantity));
    }

    @PostMapping("/promo")
    public ResponseEntity<CartAndOrderDtos.PromoValidationResponse> validatePromo(
            @AuthenticationPrincipal MediHomeUserDetails principal,
            @Valid @RequestBody CartAndOrderDtos.PromoValidationRequest req
    ) {
        return ResponseEntity.ok(checkoutService.validatePromo(principal.getId(), req));
    }
}

package com.medihome.controller;

import com.medihome.dto.CartAndOrderDtos;
import com.medihome.security.MediHomeUserDetails;
import com.medihome.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ResponseEntity<CartAndOrderDtos.PlaceOrderResponse> placeOrder(
            @AuthenticationPrincipal MediHomeUserDetails principal,
            @Valid @RequestBody CartAndOrderDtos.PlaceOrderRequest req
    ) {
        return ResponseEntity.ok(orderService.placeOrder(principal.getId(), req));
    }

    @GetMapping("/confirmation")
    public ResponseEntity<CartAndOrderDtos.OrderConfirmationResponse> getConfirmation(
            @AuthenticationPrincipal MediHomeUserDetails principal,
            @RequestParam String orderIds
    ) {
        return ResponseEntity.ok(orderService.getOrderConfirmation(principal.getId(), principal.getRole(), orderIds));
    }

    @GetMapping("/invoice")
    public ResponseEntity<CartAndOrderDtos.InvoiceResponse> getInvoice(
            @AuthenticationPrincipal MediHomeUserDetails principal,
            @RequestParam String orderIds
    ) {
        return ResponseEntity.ok(orderService.getInvoice(principal.getId(), principal.getRole(), orderIds));
    }
}

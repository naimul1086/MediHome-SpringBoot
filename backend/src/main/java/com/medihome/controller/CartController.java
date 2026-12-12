package com.medihome.controller;

import com.medihome.dto.CartAndOrderDtos;
import com.medihome.security.MediHomeUserDetails;
import com.medihome.service.CartService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public ResponseEntity<CartAndOrderDtos.CartResponse> getCart(@AuthenticationPrincipal MediHomeUserDetails principal) {
        return ResponseEntity.ok(cartService.getCart(principal.getId()));
    }

    @PostMapping("/items")
    public ResponseEntity<Map<String, Object>> addToCart(
            @AuthenticationPrincipal MediHomeUserDetails principal,
            @Valid @RequestBody CartAndOrderDtos.AddToCartRequest req
    ) {
        long count = cartService.addToCart(principal.getId(), req);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Item added to cart successfully!",
                "cart_count", count,
                "cartCount", count
        ));
    }

    @PutMapping("/items/{cartId}")
    public ResponseEntity<CartAndOrderDtos.CartResponse> updateCartItem(
            @AuthenticationPrincipal MediHomeUserDetails principal,
            @PathVariable Long cartId,
            @Valid @RequestBody CartAndOrderDtos.UpdateCartRequest req
    ) {
        return ResponseEntity.ok(cartService.updateCartItem(principal.getId(), cartId, req));
    }

    @DeleteMapping("/items/{cartId}")
    public ResponseEntity<CartAndOrderDtos.CartResponse> removeCartItem(
            @AuthenticationPrincipal MediHomeUserDetails principal,
            @PathVariable Long cartId
    ) {
        return ResponseEntity.ok(cartService.removeCartItem(principal.getId(), cartId));
    }

    @DeleteMapping
    public ResponseEntity<Map<String, Object>> clearCart(@AuthenticationPrincipal MediHomeUserDetails principal) {
        cartService.clearCart(principal.getId());
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Cart cleared successfully",
                "cartCount", 0
        ));
    }
}

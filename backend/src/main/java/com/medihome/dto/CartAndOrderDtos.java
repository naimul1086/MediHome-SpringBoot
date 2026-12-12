package com.medihome.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public class CartAndOrderDtos {

    public record AddToCartRequest(
        @NotNull Long medicineId,
        @Min(1) Integer quantity
    ) {}

    public record UpdateCartRequest(
        String action, // increase, decrease
        @Min(1) Integer quantity
    ) {}

    public record CartItemDto(
        Long cartId,
        Long medicineId,
        String name,
        BigDecimal price,
        Integer quantity,
        Integer stockQuantity,
        String category,
        String image,
        BigDecimal lineTotal
    ) {}

    public record CartResponse(
        List<CartItemDto> items,
        BigDecimal subtotal,
        BigDecimal deliveryFee,
        BigDecimal tax,
        BigDecimal total,
        long cartCount,
        List<StorefrontDtos.MedicineDto> recommendations,
        List<StorefrontDtos.MedicineDto> recentlyViewed
    ) {}

    public record CheckoutPreviewRequest(
        Long medicineId,
        Integer quantity,
        String address
    ) {}

    public record CheckoutItemDto(
        Long id,
        String name,
        BigDecimal price,
        Integer quantity,
        String image,
        Integer stockQuantity
    ) {}

    public record CheckoutPreviewResponse(
        List<CheckoutItemDto> items,
        String source, // cart or buy_now
        Map<String, BigDecimal> deliveryOptions,
        BigDecimal subtotal,
        BigDecimal tax,
        BigDecimal total,
        AuthDtos.UserSummaryDto user,
        Map<String, String> settings
    ) {}

    public record PromoValidationRequest(
        @NotBlank String promoCode,
        @NotNull BigDecimal subtotal,
        BigDecimal deliveryFee
    ) {}

    public record PromoValidationResponse(
        boolean valid,
        Long promoCodeId,
        String code,
        String discountType,
        BigDecimal discountValue,
        BigDecimal discountAmount,
        String message
    ) {}

    public record PlaceOrderItem(
        @NotNull Long id,
        @NotBlank String name,
        @NotNull BigDecimal price,
        @NotNull @Min(1) Integer quantity
    ) {}

    public record PlaceOrderRequest(
        @NotBlank String firstName,
        @NotBlank String lastName,
        @NotBlank String email,
        @NotBlank String phone,
        @NotBlank String address,
        @NotBlank String city,
        @NotBlank String postalCode,
        String instructions,
        String paymentMethod,
        String deliveryOption,
        String source,
        Long promoCodeId,
        List<PlaceOrderItem> items
    ) {}

    public record OrderDto(
        Long id,
        String orderedBy,
        String phone,
        String email,
        String address,
        String product,
        Integer quantity,
        BigDecimal unitPrice,
        BigDecimal price,
        BigDecimal deliveryCharge,
        BigDecimal discount,
        String paymentMethod,
        String specialInstruction,
        String status,
        String createdAt,
        String estimatedDelivery
    ) {}

    public record PlaceOrderResponse(
        boolean success,
        String message,
        List<Long> orderIds,
        String orderIdsParam,
        BigDecimal totalAmount
    ) {}

    public record OrderConfirmationResponse(
        List<OrderDto> orders,
        BigDecimal totalAmount,
        String orderIds,
        AuthDtos.UserSummaryDto user
    ) {}

    public record InvoiceResponse(
        List<OrderDto> orders,
        BigDecimal subtotal,
        BigDecimal deliveryFee,
        BigDecimal discount,
        BigDecimal taxAmount,
        BigDecimal totalAmount,
        String amountInWords,
        String orderIds,
        String estimatedDelivery,
        AuthDtos.UserSummaryDto user,
        Map<String, String> companyInfo
    ) {}
}

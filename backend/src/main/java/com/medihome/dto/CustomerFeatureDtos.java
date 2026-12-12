package com.medihome.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;

public class CustomerFeatureDtos {

    public record ChangePasswordRequest(
        @NotBlank String currentPassword,
        @NotBlank @Size(min = 4) String newPassword,
        @NotBlank String confirmPassword
    ) {}

    public record PrescriptionDto(
        Long id,
        Long userId,
        String patientName,
        Integer patientAge,
        String patientPhone,
        String patientEmail,
        String patientAddress,
        String imagePath,
        String specialInstructions,
        String status,
        String createdAt
    ) {}

    public record CreateOrderFromPrescriptionRequest(
        @NotBlank String patientName,
        String patientPhone,
        String patientEmail,
        String patientAddress,
        String specialInstructions
    ) {}

    public record SubmitReviewRequest(
        @NotNull Long medicineId,
        @NotNull @DecimalMin("1.0") @DecimalMax("5.0") BigDecimal rating,
        @NotBlank String reviewText
    ) {}

    public record ContactRequest(
        @NotBlank String name,
        @NotBlank @Email String email,
        String phone,
        String subject,
        @NotBlank String message,
        boolean newsletter
    ) {}

    public record NewsletterRequest(
        @NotBlank @Email String email
    ) {}

    public record DashboardResponse(
        AuthDtos.UserSummaryDto user,
        List<CartAndOrderDtos.OrderDto> recentOrders,
        List<CartAndOrderDtos.OrderDto> allOrders,
        List<PrescriptionDto> prescriptions,
        long totalOrders,
        BigDecimal totalSpent,
        int wishlistCount,
        List<StorefrontDtos.MedicineDto> userMedicines,
        long cartCount
    ) {}
}

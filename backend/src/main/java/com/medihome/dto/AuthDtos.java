package com.medihome.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AuthDtos {

    public record LoginRequest(
        @NotBlank @Email String email,
        @NotBlank String password
    ) {}

    public record SignupRequest(
        @NotBlank String name,
        @NotBlank @Email String email,
        String phone,
        @NotBlank @Size(min = 4, message = "Password must be at least 4 characters") String password,
        @NotBlank String confirmPassword
    ) {}

    public record VerifyRequest(
        @NotBlank @Email String email,
        @NotBlank @Size(min = 6, max = 6) String code
    ) {}

    public record ResendVerificationRequest(
        @NotBlank @Email String email
    ) {}

    public record BootstrapAdminRequest(
        @NotBlank String name,
        @NotBlank @Email String email,
        @NotBlank @Size(min = 6) String password
    ) {}

    public record UserSummaryDto(
        Long id,
        String name,
        String email,
        String phone,
        String address,
        String role,
        String image,
        String bio,
        boolean verified,
        String createdAt
    ) {}

    public record AuthResponse(
        boolean success,
        String message,
        String token,
        UserSummaryDto user,
        long cartCount,
        String redirectUrl,
        Boolean mailDelivered,
        String devVerificationCode
    ) {
        public AuthResponse(
            boolean success,
            String message,
            String token,
            UserSummaryDto user,
            long cartCount,
            String redirectUrl
        ) {
            this(success, message, token, user, cartCount, redirectUrl, null, null);
        }
    }
}

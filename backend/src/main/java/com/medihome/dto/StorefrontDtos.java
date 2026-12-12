package com.medihome.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public class StorefrontDtos {

    public record MedicineDto(
        Long id,
        String name,
        BigDecimal price,
        Integer stockQuantity,
        Integer soldQuantity,
        BigDecimal ratings,
        String details,
        String category,
        String image
    ) {}

    public record ReviewDto(
        Long id,
        Long userId,
        String userName,
        String userImage,
        Long medicineId,
        String medicineName,
        BigDecimal ratings,
        String quote,
        String reviewDate
    ) {}

    public record HomeResponse(
        List<MedicineDto> topProducts,
        List<String> categories,
        List<ReviewDto> reviews,
        long totalUsers,
        long totalMedicines,
        long totalOrders,
        long totalPrescriptions,
        Map<String, String> settings
    ) {}

    public record MedicinePageResponse(
        List<MedicineDto> medicines,
        List<String> categories,
        String currentCategory,
        String search,
        String priceRange,
        String availability,
        String rating,
        int page,
        int totalPages,
        long totalElements
    ) {}

    public record MedicineDetailsResponse(
        MedicineDto medicine,
        List<MedicineDto> recommendedMedicines
    ) {}
}

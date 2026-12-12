package com.medihome.mapper;

import com.medihome.dto.AdminAndChatDtos;
import com.medihome.dto.AuthDtos;
import com.medihome.dto.CartAndOrderDtos;
import com.medihome.dto.CustomerFeatureDtos;
import com.medihome.dto.StorefrontDtos;
import com.medihome.entity.*;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;

@Component
public class MediHomeMapper {

    private static final DateTimeFormatter ISO_FMT = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
    private static final DateTimeFormatter EST_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy");

    public AuthDtos.UserSummaryDto toUserDto(User user) {
        return new AuthDtos.UserSummaryDto(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getPhone(),
                user.getAddress(),
                user.getRole(),
                user.getImage(),
                user.getBio(),
                user.isVerified(),
                user.getCreatedAt() != null ? user.getCreatedAt().format(ISO_FMT) : null
        );
    }

    public StorefrontDtos.MedicineDto toMedicineDto(Medicine m) {
        return new StorefrontDtos.MedicineDto(
                m.getId(),
                m.getName(),
                m.getPrice(),
                m.getStockQuantity(),
                m.getSoldQuantity(),
                m.getRatings(),
                m.getDetails(),
                m.getCategory(),
                m.getImage()
        );
    }

    public StorefrontDtos.ReviewDto toReviewDto(Review r) {
        return new StorefrontDtos.ReviewDto(
                r.getId(),
                r.getUser().getId(),
                r.getUser().getName(),
                r.getUser().getImage(),
                r.getMedicine() != null ? r.getMedicine().getId() : null,
                r.getMedicine() != null ? r.getMedicine().getName() : null,
                r.getRatings(),
                r.getQuote(),
                r.getReviewDate() != null ? r.getReviewDate().format(ISO_FMT) : null
        );
    }

    public CartAndOrderDtos.CartItemDto toCartItemDto(CartItem item) {
        Medicine med = item.getMedicine();
        BigDecimal lineTotal = med.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
        return new CartAndOrderDtos.CartItemDto(
                item.getId(),
                med.getId(),
                med.getName(),
                med.getPrice(),
                item.getQuantity(),
                med.getStockQuantity(),
                med.getCategory(),
                med.getImage(),
                lineTotal
        );
    }

    public CartAndOrderDtos.OrderDto toOrderDto(BaseOrderRecord o) {
        int qty = o.getQuantity() == null || o.getQuantity() <= 0 ? 1 : o.getQuantity();
        BigDecimal unitPrice = o.getUnitPrice() != null && o.getUnitPrice().compareTo(BigDecimal.ZERO) > 0
                ? o.getUnitPrice()
                : o.getPrice().divide(BigDecimal.valueOf(qty), 2, RoundingMode.HALF_UP);
        String estDelivery = o.getCreatedAt() != null ? o.getCreatedAt().plusDays(3).format(EST_FMT) : null;

        return new CartAndOrderDtos.OrderDto(
                o.getId(),
                o.getOrderedBy(),
                o.getPhone(),
                o.getEmail(),
                o.getAddress(),
                o.getProduct(),
                qty,
                unitPrice,
                o.getPrice(),
                o.getDeliveryCharge(),
                o.getDiscount(),
                o.getPaymentMethod(),
                o.getSpecialInstruction(),
                o.getStatus(),
                o.getCreatedAt() != null ? o.getCreatedAt().format(ISO_FMT) : null,
                estDelivery
        );
    }

    public CustomerFeatureDtos.PrescriptionDto toPrescriptionDto(Prescription p) {
        return new CustomerFeatureDtos.PrescriptionDto(
                p.getId(),
                p.getUser().getId(),
                p.getPatientName(),
                p.getPatientAge(),
                p.getPatientPhone(),
                p.getPatientEmail(),
                p.getPatientAddress(),
                p.getImagePath(),
                p.getSpecialInstructions(),
                p.getStatus(),
                p.getCreatedAt() != null ? p.getCreatedAt().format(ISO_FMT) : null
        );
    }

    public AdminAndChatDtos.ChatMessagePayload toChatPayload(ChatMessage m) {
        return new AdminAndChatDtos.ChatMessagePayload(
                m.getId(),
                m.getSenderId(),
                m.getSenderName(),
                m.getReceiver(),
                m.getMessage(),
                m.isRead(),
                m.getTimestamp() != null ? m.getTimestamp().format(ISO_FMT) : null
        );
    }
}

package com.medihome.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public class AdminAndChatDtos {

    public record RecentActivityDto(
        String type,
        String name,
        String time
    ) {}

    public record AdminDashboardResponse(
        BigDecimal totalSales,
        long totalUsers,
        long totalOrders,
        long totalMedicines,
        List<RecentActivityDto> recentActivity,
        List<CartAndOrderDtos.OrderDto> newOrders,
        Map<String, String> settings
    ) {}

    public record PagedResponse<T>(
        List<T> items,
        int currentPage,
        int totalPages,
        long totalItems
    ) {}

    public record AdminOrderRequest(
        @NotBlank String orderCustomer,
        String orderEmail,
        String orderPhone,
        @NotBlank String orderProduct,
        @NotNull Integer orderQuantity,
        @NotNull BigDecimal orderPrice,
        String orderPayment,
        String orderStatus,
        String orderAddress,
        String orderInstructions
    ) {}

    public record UpdateOrderStatusRequest(
        @NotBlank String status
    ) {}

    public record SettingsUpdateRequest(
        String siteName,
        String siteEmail,
        String sitePhone,
        String siteAddress,
        boolean bkash,
        boolean nagad,
        boolean rocket,
        boolean cod
    ) {}

    public record MonthlyPointDto(
        int month,
        BigDecimal total
    ) {}

    public record TopMedicineSalesDto(
        String product,
        long totalSold
    ) {}

    public record AdminReportsResponse(
        List<MonthlyPointDto> salesData,
        List<TopMedicineSalesDto> topMedicines,
        List<Long> userGrowthArray,
        List<String> medicineNames,
        List<Long> medicineSales,
        Map<String, Long> orderStatusCounts
    ) {}

    public record ChatMessagePayload(
        Long id,
        Long senderId,
        String senderName,
        String receiver,
        String message,
        boolean read,
        String timestamp
    ) {}

    public record ChatSendRequest(
        Long senderId,
        String senderName,
        String receiver,
        @NotBlank String message
    ) {}

    public record ChatCustomerSummaryDto(
        Long senderId,
        String senderName,
        long unreadCount
    ) {}
}

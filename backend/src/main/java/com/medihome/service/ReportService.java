package com.medihome.service;

import com.medihome.dto.AdminAndChatDtos;
import com.medihome.entity.AllOrder;
import com.medihome.entity.Medicine;
import com.medihome.entity.User;
import com.medihome.exception.BadRequestException;
import com.medihome.repository.AllOrderRepository;
import com.medihome.repository.MedicineRepository;
import com.medihome.repository.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class ReportService {

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final AllOrderRepository allOrderRepository;
    private final UserRepository userRepository;
    private final MedicineRepository medicineRepository;

    public ReportService(
            AllOrderRepository allOrderRepository,
            UserRepository userRepository,
            MedicineRepository medicineRepository
    ) {
        this.allOrderRepository = allOrderRepository;
        this.userRepository = userRepository;
        this.medicineRepository = medicineRepository;
    }

    public AdminAndChatDtos.AdminReportsResponse getReports() {
        int currentYear = LocalDate.now().getYear();
        List<AllOrder> orders = allOrderRepository.findAllByOrderByCreatedAtDesc();
        List<User> users = userRepository.findAll();

        Map<Integer, BigDecimal> monthlySales = new TreeMap<>();
        Map<String, Long> productTotals = new LinkedHashMap<>();
        Map<String, Long> statusCounts = new LinkedHashMap<>();
        statusCounts.put("Pending", 0L);
        statusCounts.put("Processing", 0L);
        statusCounts.put("Shipped", 0L);
        statusCounts.put("Delivered", 0L);
        statusCounts.put("Cancelled", 0L);

        for (AllOrder o : orders) {
            if (o.getCreatedAt() != null && o.getCreatedAt().getYear() == currentYear) {
                int m = o.getCreatedAt().getMonthValue();
                monthlySales.merge(m, o.getPrice() != null ? o.getPrice() : BigDecimal.ZERO, BigDecimal::add);
            }
            if (o.getProduct() != null) {
                productTotals.merge(o.getProduct(), o.getQuantity() != null ? o.getQuantity().longValue() : 1L, Long::sum);
            }
            String st = o.getStatus() != null ? o.getStatus() : "Pending";
            statusCounts.merge(st, 1L, Long::sum);
        }

        List<AdminAndChatDtos.MonthlyPointDto> salesData = monthlySales.entrySet().stream()
                .map(e -> new AdminAndChatDtos.MonthlyPointDto(e.getKey(), e.getValue()))
                .toList();

        List<AdminAndChatDtos.TopMedicineSalesDto> topMedicines = productTotals.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(5)
                .map(e -> new AdminAndChatDtos.TopMedicineSalesDto(e.getKey(), e.getValue()))
                .toList();

        List<Long> userGrowth = new ArrayList<>(Collections.nCopies(12, 0L));
        for (User u : users) {
            if (u.getCreatedAt() != null && u.getCreatedAt().getYear() == currentYear) {
                int idx = u.getCreatedAt().getMonthValue() - 1;
                if (idx >= 0 && idx < 12) {
                    userGrowth.set(idx, userGrowth.get(idx) + 1);
                }
            }
        }

        List<String> medicineNames;
        List<Long> medicineSales;
        if (!topMedicines.isEmpty()) {
            medicineNames = topMedicines.stream().map(AdminAndChatDtos.TopMedicineSalesDto::product).toList();
            medicineSales = topMedicines.stream().map(AdminAndChatDtos.TopMedicineSalesDto::totalSold).toList();
        } else {
            medicineNames = List.of("Paracetamol 500mg", "Vitamin C 1000mg", "Cough Syrup", "Ibuprofen 400mg", "Antihistamine");
            medicineSales = List.of(245L, 187L, 132L, 98L, 76L);
        }

        return new AdminAndChatDtos.AdminReportsResponse(
                salesData, topMedicines, userGrowth, medicineNames, medicineSales, statusCounts
        );
    }

    public String generateCsvReport(String reportType) {
        StringBuilder sb = new StringBuilder();
        switch (reportType.toLowerCase()) {
            case "sales", "orders" -> {
                sb.append("Order ID,Customer,Phone,Email,Product,Quantity,Price,Payment Method,Status,Date\n");
                for (AllOrder row : allOrderRepository.findAllByOrderByCreatedAtDesc()) {
                    sb.append(csvRow(
                            row.getId(), row.getOrderedBy(), row.getPhone(), row.getEmail(),
                            row.getProduct(), row.getQuantity(), row.getPrice(), row.getPaymentMethod(),
                            row.getStatus(), row.getCreatedAt() != null ? row.getCreatedAt().format(TS_FMT) : ""
                    ));
                }
            }
            case "users" -> {
                sb.append("User ID,Name,Email,Phone,Address,Role,Registration Date\n");
                for (User row : userRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"))) {
                    sb.append(csvRow(
                            row.getId(), row.getName(), row.getEmail(), row.getPhone(),
                            row.getAddress(), row.getRole(), row.getCreatedAt() != null ? row.getCreatedAt().format(TS_FMT) : ""
                    ));
                }
            }
            case "medicines" -> {
                sb.append("Medicine ID,Name,Price,Stock Quantity,Sold Quantity,Rating,Category,Details\n");
                for (Medicine row : medicineRepository.findAll(Sort.by(Sort.Direction.ASC, "name"))) {
                    sb.append(csvRow(
                            row.getId(), row.getName(), row.getPrice(), row.getStockQuantity(),
                            row.getSoldQuantity(), row.getRatings(), row.getCategory(), row.getDetails()
                    ));
                }
            }
            default -> throw new BadRequestException("Invalid report type");
        }
        return sb.toString();
    }

    private String csvRow(Object... values) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) line.append(',');
            String s = values[i] == null ? "" : String.valueOf(values[i]);
            line.append('"').append(s.replace("\"", "\"\"")).append('"');
        }
        line.append('\n');
        return line.toString();
    }
}

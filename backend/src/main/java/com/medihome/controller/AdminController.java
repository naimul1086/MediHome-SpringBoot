package com.medihome.controller;

import com.medihome.dto.AdminAndChatDtos;
import com.medihome.dto.AuthDtos;
import com.medihome.dto.CartAndOrderDtos;
import com.medihome.dto.StorefrontDtos;
import com.medihome.security.MediHomeUserDetails;
import com.medihome.service.AdminService;
import com.medihome.service.ReportService;
import com.medihome.service.SettingsService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;
    private final SettingsService settingsService;
    private final ReportService reportService;

    public AdminController(AdminService adminService, SettingsService settingsService, ReportService reportService) {
        this.adminService = adminService;
        this.settingsService = settingsService;
        this.reportService = reportService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<AdminAndChatDtos.AdminDashboardResponse> dashboard() {
        return ResponseEntity.ok(adminService.getDashboard());
    }

    // ---- Users ----
    @GetMapping("/users")
    public ResponseEntity<AdminAndChatDtos.PagedResponse<AuthDtos.UserSummaryDto>> listUsers(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(adminService.listUsers(page, size));
    }

    @GetMapping("/users/{id}")
    public ResponseEntity<AuthDtos.UserSummaryDto> getUser(@PathVariable Long id) {
        return ResponseEntity.ok(adminService.getUser(id));
    }

    @PostMapping(value = "/users", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AuthDtos.UserSummaryDto> addUser(
            @RequestParam String userName,
            @RequestParam String userEmail,
            @RequestParam(required = false) String userPhone,
            @RequestParam String userPassword,
            @RequestParam(required = false) String userAddress,
            @RequestParam(defaultValue = "customer") String userRole,
            @RequestParam(required = false) MultipartFile userImage
    ) {
        return ResponseEntity.ok(adminService.addUser(userName, userEmail, userPhone, userPassword, userAddress, userRole, userImage));
    }

    @PutMapping(value = "/users/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AuthDtos.UserSummaryDto> editUser(
            @PathVariable Long id,
            @RequestParam(required = false) String userName,
            @RequestParam(required = false) String userEmail,
            @RequestParam(required = false) String userPhone,
            @RequestParam(required = false) String userAddress,
            @RequestParam(required = false) String userRole,
            @RequestParam(required = false) MultipartFile userImage
    ) {
        return ResponseEntity.ok(adminService.editUser(id, userName, userEmail, userPhone, userAddress, userRole, userImage));
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<Map<String, Object>> deleteUser(@PathVariable Long id) {
        adminService.deleteUser(id);
        return ResponseEntity.ok(Map.of("success", true, "message", "User deleted successfully!"));
    }

    // ---- Medicines ----
    @GetMapping("/medicines")
    public ResponseEntity<AdminAndChatDtos.PagedResponse<StorefrontDtos.MedicineDto>> listMedicines(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(adminService.listMedicines(page, size));
    }

    @GetMapping("/medicines/{id}")
    public ResponseEntity<StorefrontDtos.MedicineDto> getMedicine(@PathVariable Long id) {
        return ResponseEntity.ok(adminService.getMedicine(id));
    }

    @PostMapping(value = "/medicines", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<StorefrontDtos.MedicineDto> addMedicine(
            @RequestParam String medicineName,
            @RequestParam BigDecimal medicinePrice,
            @RequestParam(defaultValue = "0") Integer medicineStock,
            @RequestParam(defaultValue = "0") BigDecimal medicineRating,
            @RequestParam(required = false) String medicineDetails,
            @RequestParam(defaultValue = "General") String medicineCategory,
            @RequestParam(required = false) MultipartFile medicineImage
    ) {
        return ResponseEntity.ok(adminService.addMedicine(
                medicineName, medicinePrice, medicineStock, medicineRating, medicineDetails, medicineCategory, medicineImage
        ));
    }

    @PutMapping(value = "/medicines/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<StorefrontDtos.MedicineDto> editMedicine(
            @PathVariable Long id,
            @RequestParam(required = false) String medicineName,
            @RequestParam(required = false) BigDecimal medicinePrice,
            @RequestParam(required = false) Integer medicineStock,
            @RequestParam(required = false) BigDecimal medicineRating,
            @RequestParam(required = false) String medicineDetails,
            @RequestParam(required = false) String medicineCategory,
            @RequestParam(required = false) MultipartFile medicineImage
    ) {
        return ResponseEntity.ok(adminService.editMedicine(
                id, medicineName, medicinePrice, medicineStock, medicineRating, medicineDetails, medicineCategory, medicineImage
        ));
    }

    @DeleteMapping("/medicines/{id}")
    public ResponseEntity<Map<String, Object>> deleteMedicine(@PathVariable Long id) {
        adminService.deleteMedicine(id);
        return ResponseEntity.ok(Map.of("success", true, "message", "Medicine deleted successfully!"));
    }

    // ---- Orders ----
    @GetMapping("/orders")
    public ResponseEntity<AdminAndChatDtos.PagedResponse<CartAndOrderDtos.OrderDto>> listOrders(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(adminService.listOrders(page, size));
    }

    @GetMapping("/orders/{id}")
    public ResponseEntity<CartAndOrderDtos.OrderDto> getOrder(@PathVariable Long id) {
        return ResponseEntity.ok(adminService.getOrder(id));
    }

    @PostMapping("/orders")
    public ResponseEntity<CartAndOrderDtos.OrderDto> addOrder(@Valid @RequestBody AdminAndChatDtos.AdminOrderRequest req) {
        return ResponseEntity.ok(adminService.addOrder(req));
    }

    @PutMapping("/orders/{id}")
    public ResponseEntity<CartAndOrderDtos.OrderDto> editOrder(
            @PathVariable Long id,
            @Valid @RequestBody AdminAndChatDtos.AdminOrderRequest req
    ) {
        return ResponseEntity.ok(adminService.editOrder(id, req));
    }

    @PatchMapping("/orders/{id}/status")
    public ResponseEntity<CartAndOrderDtos.OrderDto> updateOrderStatus(
            @PathVariable Long id,
            @Valid @RequestBody AdminAndChatDtos.UpdateOrderStatusRequest req
    ) {
        return ResponseEntity.ok(adminService.updateOrderStatus(id, req.status()));
    }

    @DeleteMapping("/orders/{id}")
    public ResponseEntity<Map<String, Object>> deleteOrder(@PathVariable Long id) {
        adminService.deleteOrder(id);
        return ResponseEntity.ok(Map.of("success", true, "message", "Order deleted successfully!"));
    }

    // ---- Settings & Reports & Profile ----
    @GetMapping("/settings")
    public ResponseEntity<Map<String, String>> getSettings() {
        return ResponseEntity.ok(settingsService.getAllSettings());
    }

    @PutMapping("/settings")
    public ResponseEntity<Map<String, Object>> updateSettings(@RequestBody AdminAndChatDtos.SettingsUpdateRequest req) {
        Map<String, String> updated = settingsService.updateSettings(req);
        return ResponseEntity.ok(Map.of("success", true, "message", "Settings updated successfully!", "settings", updated));
    }

    @GetMapping("/reports")
    public ResponseEntity<AdminAndChatDtos.AdminReportsResponse> getReports() {
        return ResponseEntity.ok(reportService.getReports());
    }

    @GetMapping("/export/{reportType}")
    public ResponseEntity<byte[]> exportReport(@PathVariable String reportType) {
        String csv = reportService.generateCsvReport(reportType);
        String ts = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String filename = reportType.toLowerCase() + "_report_" + ts + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    @PutMapping(value = "/profile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> updateProfile(
            @AuthenticationPrincipal MediHomeUserDetails principal,
            @RequestParam(required = false) String adminName,
            @RequestParam(required = false) String adminEmail,
            @RequestParam(required = false) String adminPhone,
            @RequestParam(required = false) String adminBio,
            @RequestParam(required = false) MultipartFile adminProfileImage
    ) {
        AuthDtos.UserSummaryDto updated = adminService.updateAdminProfile(
                principal.getId(), adminName, adminEmail, adminPhone, adminBio, adminProfileImage
        );
        return ResponseEntity.ok(Map.of("success", true, "message", "Profile updated successfully!", "user", updated));
    }
}

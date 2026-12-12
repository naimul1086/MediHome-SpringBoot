package com.medihome.service;

import com.medihome.dto.AdminAndChatDtos;
import com.medihome.dto.AuthDtos;
import com.medihome.dto.CartAndOrderDtos;
import com.medihome.dto.StorefrontDtos;
import com.medihome.entity.*;
import com.medihome.exception.BadRequestException;
import com.medihome.exception.ResourceNotFoundException;
import com.medihome.mapper.MediHomeMapper;
import com.medihome.repository.*;
import com.medihome.storage.FileStorageService;
import com.medihome.validation.FileUploadValidator;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class AdminService {

    private final UserRepository userRepository;
    private final MedicineRepository medicineRepository;
    private final AllOrderRepository allOrderRepository;
    private final OrderRepository orderRepository;
    private final DbOrderRepository dbOrderRepository;
    private final SettingsService settingsService;
    private final PasswordEncoder passwordEncoder;
    private final FileUploadValidator fileValidator;
    private final FileStorageService fileStorageService;
    private final MediHomeMapper mapper;

    public AdminService(
            UserRepository userRepository,
            MedicineRepository medicineRepository,
            AllOrderRepository allOrderRepository,
            OrderRepository orderRepository,
            DbOrderRepository dbOrderRepository,
            SettingsService settingsService,
            PasswordEncoder passwordEncoder,
            FileUploadValidator fileValidator,
            FileStorageService fileStorageService,
            MediHomeMapper mapper
    ) {
        this.userRepository = userRepository;
        this.medicineRepository = medicineRepository;
        this.allOrderRepository = allOrderRepository;
        this.orderRepository = orderRepository;
        this.dbOrderRepository = dbOrderRepository;
        this.settingsService = settingsService;
        this.passwordEncoder = passwordEncoder;
        this.fileValidator = fileValidator;
        this.fileStorageService = fileStorageService;
        this.mapper = mapper;
    }

    public AdminAndChatDtos.AdminDashboardResponse getDashboard() {
        BigDecimal totalSales = allOrderRepository.sumTotalSales();
        long totalUsers = userRepository.count();
        long totalOrders = allOrderRepository.count();
        long totalMedicines = medicineRepository.count();

        List<AdminAndChatDtos.RecentActivityDto> activity = new ArrayList<>();
        for (User u : userRepository.findTop5ByOrderByCreatedAtDesc()) {
            activity.add(new AdminAndChatDtos.RecentActivityDto(
                    "user", u.getName(), u.getCreatedAt() != null ? u.getCreatedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) : ""
            ));
        }
        for (AllOrder o : allOrderRepository.findTop5ByOrderByCreatedAtDesc()) {
            activity.add(new AdminAndChatDtos.RecentActivityDto(
                    "order", o.getOrderedBy(), o.getCreatedAt() != null ? o.getCreatedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) : ""
            ));
        }
        activity.sort(Comparator.comparing(AdminAndChatDtos.RecentActivityDto::time).reversed());
        List<AdminAndChatDtos.RecentActivityDto> topActivity = activity.stream().limit(5).toList();

        List<CartAndOrderDtos.OrderDto> newOrders = allOrderRepository
                .findTop5ByStatusInOrderByCreatedAtDesc(List.of("Pending", "New"))
                .stream().map(mapper::toOrderDto).toList();

        return new AdminAndChatDtos.AdminDashboardResponse(
                totalSales != null ? totalSales : BigDecimal.ZERO,
                totalUsers,
                totalOrders,
                totalMedicines,
                topActivity,
                newOrders,
                settingsService.getAllSettings()
        );
    }

    // ---- Users CRUD ----
    public AdminAndChatDtos.PagedResponse<AuthDtos.UserSummaryDto> listUsers(int page, int size) {
        int safePage = Math.max(1, page);
        int safeSize = size <= 0 ? 10 : size;
        Page<User> result = userRepository.findAllByOrderByIdAsc(PageRequest.of(safePage - 1, safeSize));
        return new AdminAndChatDtos.PagedResponse<>(
                result.getContent().stream().map(mapper::toUserDto).toList(),
                safePage,
                Math.max(1, result.getTotalPages()),
                result.getTotalElements()
        );
    }

    public AuthDtos.UserSummaryDto getUser(Long id) {
        return mapper.toUserDto(userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found")));
    }

    @Transactional
    public AuthDtos.UserSummaryDto addUser(
            String name, String email, String phone, String password, String address, String role, MultipartFile image
    ) {
        String normalizedEmail = email.trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new BadRequestException("Email already registered");
        }
        User u = new User();
        u.setName(name.trim());
        u.setEmail(normalizedEmail);
        u.setPhone(phone);
        u.setPassword(passwordEncoder.encode(password));
        u.setAddress(address);
        u.setRole(role != null && !role.isBlank() ? role.toLowerCase() : "customer");
        u.setVerified(true);

        if (image != null && !image.isEmpty()) {
            fileValidator.validateImageFile(image);
            u.setImage(fileStorageService.storeUpload(image));
        }

        return mapper.toUserDto(userRepository.save(u));
    }

    @Transactional
    public AuthDtos.UserSummaryDto editUser(
            Long id, String name, String email, String phone, String address, String role, MultipartFile image
    ) {
        User u = userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (name != null && !name.isBlank()) u.setName(name.trim());
        if (email != null && !email.isBlank()) u.setEmail(email.trim().toLowerCase());
        if (phone != null) u.setPhone(phone);
        if (address != null) u.setAddress(address);
        if (role != null && !role.isBlank()) u.setRole(role.toLowerCase());

        if (image != null && !image.isEmpty()) {
            fileValidator.validateImageFile(image);
            u.setImage(fileStorageService.storeUpload(image));
        }

        return mapper.toUserDto(userRepository.save(u));
    }

    @Transactional
    public void deleteUser(Long id) {
        if (!userRepository.existsById(id)) {
            throw new ResourceNotFoundException("User not found");
        }
        userRepository.deleteById(id);
    }

    // ---- Medicines CRUD ----
    public AdminAndChatDtos.PagedResponse<StorefrontDtos.MedicineDto> listMedicines(int page, int size) {
        int safePage = Math.max(1, page);
        int safeSize = size <= 0 ? 10 : size;
        Page<Medicine> result = medicineRepository.findAll(PageRequest.of(safePage - 1, safeSize));
        return new AdminAndChatDtos.PagedResponse<>(
                result.getContent().stream().map(mapper::toMedicineDto).toList(),
                safePage,
                Math.max(1, result.getTotalPages()),
                result.getTotalElements()
        );
    }

    public StorefrontDtos.MedicineDto getMedicine(Long id) {
        return mapper.toMedicineDto(medicineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Medicine not found")));
    }

    @Transactional
    public StorefrontDtos.MedicineDto addMedicine(
            String name, BigDecimal price, Integer stock, BigDecimal rating, String details, String category, MultipartFile image
    ) {
        Medicine m = new Medicine();
        m.setName(name.trim());
        m.setPrice(price);
        m.setStockQuantity(stock != null ? stock : 0);
        m.setSoldQuantity(0);
        m.setRatings(rating != null ? rating : BigDecimal.ZERO);
        m.setDetails(details);
        m.setCategory(category != null && !category.isBlank() ? category : "General");

        if (image != null && !image.isEmpty()) {
            fileValidator.validateImageFile(image);
            m.setImage(fileStorageService.storeUpload(image));
        }
        return mapper.toMedicineDto(medicineRepository.save(m));
    }

    @Transactional
    public StorefrontDtos.MedicineDto editMedicine(
            Long id, String name, BigDecimal price, Integer stock, BigDecimal rating, String details, String category, MultipartFile image
    ) {
        Medicine m = medicineRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Medicine not found"));
        if (name != null && !name.isBlank()) m.setName(name.trim());
        if (price != null) m.setPrice(price);
        if (stock != null) m.setStockQuantity(stock);
        if (rating != null) m.setRatings(rating);
        if (details != null) m.setDetails(details);
        if (category != null && !category.isBlank()) m.setCategory(category);

        if (image != null && !image.isEmpty()) {
            fileValidator.validateImageFile(image);
            m.setImage(fileStorageService.storeUpload(image));
        }
        return mapper.toMedicineDto(medicineRepository.save(m));
    }

    @Transactional
    public void deleteMedicine(Long id) {
        if (!medicineRepository.existsById(id)) {
            throw new ResourceNotFoundException("Medicine not found");
        }
        medicineRepository.deleteById(id);
    }

    // ---- Orders CRUD ----
    public AdminAndChatDtos.PagedResponse<CartAndOrderDtos.OrderDto> listOrders(int page, int size) {
        int safePage = Math.max(1, page);
        int safeSize = size <= 0 ? 10 : size;
        Page<AllOrder> result = allOrderRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(safePage - 1, safeSize));
        return new AdminAndChatDtos.PagedResponse<>(
                result.getContent().stream().map(mapper::toOrderDto).toList(),
                safePage,
                Math.max(1, result.getTotalPages()),
                result.getTotalElements()
        );
    }

    public CartAndOrderDtos.OrderDto getOrder(Long id) {
        return mapper.toOrderDto(allOrderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found")));
    }

    @Transactional
    public CartAndOrderDtos.OrderDto addOrder(AdminAndChatDtos.AdminOrderRequest req) {
        int qty = Math.max(1, req.orderQuantity());
        BigDecimal unitPrice = req.orderPrice().divide(BigDecimal.valueOf(qty), 2, RoundingMode.HALF_UP);

        AllOrder ao = new AllOrder();
        applyAdminOrderFields(ao, req, qty, unitPrice);
        AllOrder saved = allOrderRepository.save(ao);

        Order o = new Order();
        applyAdminOrderFields(o, req, qty, unitPrice);
        orderRepository.save(o);

        DbOrder db = new DbOrder();
        applyAdminOrderFields(db, req, qty, unitPrice);
        dbOrderRepository.save(db);

        return mapper.toOrderDto(saved);
    }

    @Transactional
    public CartAndOrderDtos.OrderDto editOrder(Long id, AdminAndChatDtos.AdminOrderRequest req) {
        AllOrder original = allOrderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));

        int qty = Math.max(1, req.orderQuantity());
        int qtyDiff = qty - original.getQuantity();
        if (qtyDiff > 0) {
            medicineRepository.findFirstByNameIgnoreCase(req.orderProduct()).ifPresent(med -> {
                int newStock = med.getStockQuantity() - qtyDiff;
                if (newStock < 0) {
                    throw new BadRequestException("Not enough stock available!");
                }
                med.setStockQuantity(newStock);
                medicineRepository.save(med);
            });
        }

        BigDecimal unitPrice = req.orderPrice().divide(BigDecimal.valueOf(qty), 2, RoundingMode.HALF_UP);
        applyAdminOrderFields(original, req, qty, unitPrice);
        AllOrder saved = allOrderRepository.save(original);

        orderRepository.findById(id).ifPresent(o -> {
            applyAdminOrderFields(o, req, qty, unitPrice);
            orderRepository.save(o);
        });
        dbOrderRepository.findById(id).ifPresent(db -> {
            applyAdminOrderFields(db, req, qty, unitPrice);
            dbOrderRepository.save(db);
        });

        return mapper.toOrderDto(saved);
    }

    @Transactional
    public CartAndOrderDtos.OrderDto updateOrderStatus(Long id, String status) {
        AllOrder ao = allOrderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        ao.setStatus(status);
        AllOrder saved = allOrderRepository.save(ao);

        orderRepository.findById(id).ifPresent(o -> {
            o.setStatus(status);
            orderRepository.save(o);
        });
        dbOrderRepository.findById(id).ifPresent(db -> {
            db.setStatus(status);
            dbOrderRepository.save(db);
        });
        return mapper.toOrderDto(saved);
    }

    @Transactional
    public void deleteOrder(Long id) {
        if (!allOrderRepository.existsById(id)) {
            throw new ResourceNotFoundException("Order not found");
        }
        allOrderRepository.deleteById(id);
        orderRepository.findById(id).ifPresent(orderRepository::delete);
        dbOrderRepository.findById(id).ifPresent(dbOrderRepository::delete);
    }

    @Transactional
    public AuthDtos.UserSummaryDto updateAdminProfile(
            Long adminId, String name, String email, String phone, String bio, MultipartFile image
    ) {
        User admin = userRepository.findById(adminId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin not found"));
        if (name != null && !name.isBlank()) admin.setName(name.trim());
        if (email != null && !email.isBlank()) admin.setEmail(email.trim().toLowerCase());
        if (phone != null) admin.setPhone(phone);
        if (bio != null) admin.setBio(bio);
        if (image != null && !image.isEmpty()) {
            fileValidator.validateImageFile(image);
            admin.setImage(fileStorageService.storeUpload(image));
        }
        return mapper.toUserDto(userRepository.save(admin));
    }

    private void applyAdminOrderFields(BaseOrderRecord target, AdminAndChatDtos.AdminOrderRequest req, int qty, BigDecimal unitPrice) {
        target.setOrderedBy(req.orderCustomer());
        target.setEmail(req.orderEmail());
        target.setPhone(req.orderPhone());
        target.setProduct(req.orderProduct());
        target.setQuantity(qty);
        target.setUnitPrice(unitPrice);
        target.setPrice(req.orderPrice());
        target.setPaymentMethod(req.orderPayment() != null && !req.orderPayment().isBlank() ? req.orderPayment() : "cod");
        target.setStatus(req.orderStatus() != null && !req.orderStatus().isBlank() ? req.orderStatus() : "Pending");
        target.setAddress(req.orderAddress());
        target.setSpecialInstruction(req.orderInstructions());
    }
}

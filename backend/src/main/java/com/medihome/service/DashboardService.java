package com.medihome.service;

import com.medihome.dto.AuthDtos;
import com.medihome.dto.CartAndOrderDtos;
import com.medihome.dto.CustomerFeatureDtos;
import com.medihome.dto.StorefrontDtos;
import com.medihome.entity.*;
import com.medihome.exception.BadRequestException;
import com.medihome.exception.ResourceNotFoundException;
import com.medihome.mapper.MediHomeMapper;
import com.medihome.repository.*;
import com.medihome.storage.FileStorageService;
import com.medihome.validation.FileUploadValidator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.*;

@Service
public class DashboardService {

    private final UserRepository userRepository;
    private final DbOrderRepository dbOrderRepository;
    private final AllOrderRepository allOrderRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final MedicineRepository medicineRepository;
    private final CartItemRepository cartItemRepository;
    private final PasswordEncoder passwordEncoder;
    private final FileUploadValidator fileValidator;
    private final FileStorageService fileStorageService;
    private final MediHomeMapper mapper;

    public DashboardService(
            UserRepository userRepository,
            DbOrderRepository dbOrderRepository,
            AllOrderRepository allOrderRepository,
            PrescriptionRepository prescriptionRepository,
            MedicineRepository medicineRepository,
            CartItemRepository cartItemRepository,
            PasswordEncoder passwordEncoder,
            FileUploadValidator fileValidator,
            FileStorageService fileStorageService,
            MediHomeMapper mapper
    ) {
        this.userRepository = userRepository;
        this.dbOrderRepository = dbOrderRepository;
        this.allOrderRepository = allOrderRepository;
        this.prescriptionRepository = prescriptionRepository;
        this.medicineRepository = medicineRepository;
        this.cartItemRepository = cartItemRepository;
        this.passwordEncoder = passwordEncoder;
        this.fileValidator = fileValidator;
        this.fileStorageService = fileStorageService;
        this.mapper = mapper;
    }

    public CustomerFeatureDtos.DashboardResponse getDashboard(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        List<DbOrder> recent = dbOrderRepository.findTop5ByEmailIgnoreCaseOrderByCreatedAtDesc(user.getEmail());
        List<DbOrder> all = dbOrderRepository.findByEmailIgnoreCaseOrderByCreatedAtDesc(user.getEmail());
        List<Prescription> prescriptions = prescriptionRepository.findByUserIdOrderByCreatedAtDesc(userId);
        long totalOrders = dbOrderRepository.countByEmailIgnoreCase(user.getEmail());
        BigDecimal totalSpent = dbOrderRepository.sumPriceByEmail(user.getEmail());

        Set<String> orderedProductNames = new LinkedHashSet<>();
        for (DbOrder o : all) {
            if (o.getProduct() != null) {
                orderedProductNames.add(o.getProduct());
            }
        }

        List<StorefrontDtos.MedicineDto> userMedicines = new ArrayList<>();
        for (String name : orderedProductNames) {
            medicineRepository.findFirstByNameIgnoreCase(name)
                    .map(mapper::toMedicineDto)
                    .ifPresent(userMedicines::add);
        }

        long cartCount = cartItemRepository.countByUserId(userId);

        return new CustomerFeatureDtos.DashboardResponse(
                mapper.toUserDto(user),
                recent.stream().map(mapper::toOrderDto).toList(),
                all.stream().map(mapper::toOrderDto).toList(),
                prescriptions.stream().map(mapper::toPrescriptionDto).toList(),
                totalOrders,
                totalSpent != null ? totalSpent : BigDecimal.ZERO,
                8,
                userMedicines,
                cartCount
        );
    }

    @Transactional
    public AuthDtos.UserSummaryDto updateProfile(
            Long userId,
            String name,
            String email,
            String phone,
            String address,
            MultipartFile profileImage
    ) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (name != null && !name.isBlank()) user.setName(name.trim());
        if (email != null && !email.isBlank()) user.setEmail(email.trim().toLowerCase());
        if (phone != null) user.setPhone(phone.trim());
        if (address != null) user.setAddress(address.trim());

        if (profileImage != null && !profileImage.isEmpty()) {
            fileValidator.validateImageFile(profileImage);
            String imagePath = fileStorageService.storeUpload(profileImage);
            user.setImage(imagePath);
        }

        return mapper.toUserDto(userRepository.save(user));
    }

    @Transactional
    public void changePassword(Long userId, CustomerFeatureDtos.ChangePasswordRequest req) {
        if (!req.newPassword().equals(req.confirmPassword())) {
            throw new BadRequestException("New passwords do not match");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!passwordEncoder.matches(req.currentPassword(), user.getPassword())) {
            throw new BadRequestException("Current password is incorrect");
        }

        user.setPassword(passwordEncoder.encode(req.newPassword()));
        userRepository.save(user);
    }

    public Map<String, Object> resolveReorder(Long userId, Long orderId) {
        AllOrder order = allOrderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        Medicine medicine = medicineRepository.findFirstByNameIgnoreCase(order.getProduct())
                .orElseThrow(() -> new ResourceNotFoundException("Medicine not found"));
        return Map.of(
                "medicineId", medicine.getId(),
                "quantity", order.getQuantity(),
                "redirectUrl", "/pages/checkout.html?medicineId=" + medicine.getId() + "&quantity=" + order.getQuantity()
        );
    }

    public Map<String, Object> resolveLatestReorder(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        DbOrder order = dbOrderRepository.findFirstByEmailIgnoreCaseOrderByCreatedAtDesc(user.getEmail())
                .orElseThrow(() -> new ResourceNotFoundException("No recent orders found"));
        Medicine medicine = medicineRepository.findFirstByNameIgnoreCase(order.getProduct())
                .orElseThrow(() -> new ResourceNotFoundException("Medicine not found"));
        return Map.of(
                "medicineId", medicine.getId(),
                "quantity", order.getQuantity(),
                "redirectUrl", "/pages/checkout.html?medicineId=" + medicine.getId() + "&quantity=" + order.getQuantity()
        );
    }
}

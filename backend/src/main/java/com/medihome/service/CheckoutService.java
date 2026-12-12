package com.medihome.service;

import com.medihome.dto.CartAndOrderDtos;
import com.medihome.entity.CartItem;
import com.medihome.entity.Medicine;
import com.medihome.entity.PromoCode;
import com.medihome.entity.User;
import com.medihome.exception.BadRequestException;
import com.medihome.exception.ResourceNotFoundException;
import com.medihome.mapper.MediHomeMapper;
import com.medihome.repository.*;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CheckoutService {

    private static final BigDecimal CHECKOUT_TAX_RATE = new BigDecimal("0.05");

    private final UserRepository userRepository;
    private final MedicineRepository medicineRepository;
    private final CartItemRepository cartItemRepository;
    private final PromoCodeRepository promoCodeRepository;
    private final UserPromoCodeRepository userPromoCodeRepository;
    private final SettingsService settingsService;
    private final MediHomeMapper mapper;

    public CheckoutService(
            UserRepository userRepository,
            MedicineRepository medicineRepository,
            CartItemRepository cartItemRepository,
            PromoCodeRepository promoCodeRepository,
            UserPromoCodeRepository userPromoCodeRepository,
            SettingsService settingsService,
            MediHomeMapper mapper
    ) {
        this.userRepository = userRepository;
        this.medicineRepository = medicineRepository;
        this.cartItemRepository = cartItemRepository;
        this.promoCodeRepository = promoCodeRepository;
        this.userPromoCodeRepository = userPromoCodeRepository;
        this.settingsService = settingsService;
        this.mapper = mapper;
    }

    public CartAndOrderDtos.CheckoutPreviewResponse preview(Long userId, Long medicineId, Integer quantity) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        String address = user.getAddress() != null ? user.getAddress() : "";
        Map<String, BigDecimal> deliveryOptions = computeDeliveryOptions(address);

        List<CartAndOrderDtos.CheckoutItemDto> items;
        String source;

        if (medicineId != null) {
            int qty = quantity == null || quantity < 1 ? 1 : quantity;
            Medicine med = medicineRepository.findById(medicineId)
                    .orElseThrow(() -> new ResourceNotFoundException("Medicine not found"));
            if (med.getStockQuantity() < qty) {
                throw new BadRequestException("Not enough stock available");
            }
            items = List.of(new CartAndOrderDtos.CheckoutItemDto(
                    med.getId(), med.getName(), med.getPrice(), qty, med.getImage(), med.getStockQuantity()
            ));
            source = "buy_now";
        } else {
            List<CartItem> cartItems = cartItemRepository.findByUserIdOrderByIdAsc(userId);
            if (cartItems.isEmpty()) {
                throw new BadRequestException("Your cart is empty");
            }
            items = cartItems.stream().map(c -> new CartAndOrderDtos.CheckoutItemDto(
                    c.getMedicine().getId(),
                    c.getMedicine().getName(),
                    c.getMedicine().getPrice(),
                    c.getQuantity(),
                    c.getMedicine().getImage(),
                    c.getMedicine().getStockQuantity()
            )).toList();
            source = "cart";
        }

        BigDecimal subtotal = items.stream()
                .map(i -> i.price().multiply(BigDecimal.valueOf(i.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal tax = subtotal.multiply(CHECKOUT_TAX_RATE).setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = subtotal.add(tax).setScale(2, RoundingMode.HALF_UP);

        return new CartAndOrderDtos.CheckoutPreviewResponse(
                items,
                source,
                deliveryOptions,
                subtotal,
                tax,
                total,
                mapper.toUserDto(user),
                settingsService.getAllSettings()
        );
    }

    public CartAndOrderDtos.PromoValidationResponse validatePromo(Long userId, CartAndOrderDtos.PromoValidationRequest req) {
        String code = req.promoCode().trim().toUpperCase();
        PromoCode promo = promoCodeRepository.findValidPromoCode(code, LocalDate.now()).orElse(null);
        if (promo == null) {
            throw new BadRequestException("Invalid or expired promo code");
        }
        if (userPromoCodeRepository.existsByUserIdAndPromoCodeId(userId, promo.getId())) {
            throw new BadRequestException("You have already used this promo code");
        }

        BigDecimal deliveryFee = req.deliveryFee() != null ? req.deliveryFee() : new BigDecimal("70.00");
        BigDecimal discount = computeDiscount(promo, req.subtotal(), deliveryFee);

        return new CartAndOrderDtos.PromoValidationResponse(
                true,
                promo.getId(),
                promo.getCode(),
                promo.getDiscountType(),
                promo.getDiscountValue(),
                discount,
                "Promo code applied successfully!"
        );
    }

    public Map<String, BigDecimal> computeDeliveryOptions(String address) {
        boolean insideDhaka = address != null && address.toLowerCase().contains("dhaka");
        Map<String, BigDecimal> options = new LinkedHashMap<>();
        if (insideDhaka) {
            options.put("standard", new BigDecimal("70.00"));
            options.put("fast", new BigDecimal("100.00"));
            options.put("sameday", new BigDecimal("150.00"));
        } else {
            options.put("standard", new BigDecimal("120.00"));
            options.put("fast", new BigDecimal("150.00"));
        }
        return options;
    }

    public BigDecimal computeDiscount(PromoCode promo, BigDecimal subtotal, BigDecimal deliveryFee) {
        return switch (promo.getDiscountType()) {
            case "percentage" -> subtotal.multiply(promo.getDiscountValue())
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            case "fixed" -> promo.getDiscountValue().setScale(2, RoundingMode.HALF_UP);
            case "free_delivery" -> deliveryFee.setScale(2, RoundingMode.HALF_UP);
            default -> BigDecimal.ZERO;
        };
    }
}

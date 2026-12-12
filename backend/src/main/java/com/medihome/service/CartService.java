package com.medihome.service;

import com.medihome.dto.CartAndOrderDtos;
import com.medihome.dto.StorefrontDtos;
import com.medihome.entity.CartItem;
import com.medihome.entity.Medicine;
import com.medihome.entity.User;
import com.medihome.exception.BadRequestException;
import com.medihome.exception.ResourceNotFoundException;
import com.medihome.mapper.MediHomeMapper;
import com.medihome.repository.CartItemRepository;
import com.medihome.repository.MedicineRepository;
import com.medihome.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
public class CartService {

    private static final BigDecimal CART_DELIVERY_FEE = new BigDecimal("50.00");
    private static final BigDecimal CART_TAX_RATE = new BigDecimal("0.10");

    private final CartItemRepository cartItemRepository;
    private final MedicineRepository medicineRepository;
    private final UserRepository userRepository;
    private final MediHomeMapper mapper;

    public CartService(
            CartItemRepository cartItemRepository,
            MedicineRepository medicineRepository,
            UserRepository userRepository,
            MediHomeMapper mapper
    ) {
        this.cartItemRepository = cartItemRepository;
        this.medicineRepository = medicineRepository;
        this.userRepository = userRepository;
        this.mapper = mapper;
    }

    public CartAndOrderDtos.CartResponse getCart(Long userId) {
        List<CartItem> cartItems = cartItemRepository.findByUserIdOrderByIdAsc(userId);
        List<CartAndOrderDtos.CartItemDto> itemDtos = cartItems.stream().map(mapper::toCartItemDto).toList();

        BigDecimal subtotal = itemDtos.stream()
                .map(CartAndOrderDtos.CartItemDto::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal tax = subtotal.multiply(CART_TAX_RATE).setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = subtotal.add(CART_DELIVERY_FEE).add(tax).setScale(2, RoundingMode.HALF_UP);

        List<StorefrontDtos.MedicineDto> recommendations;
        if (!cartItems.isEmpty()) {
            List<Long> ids = cartItems.stream().map(c -> c.getMedicine().getId()).toList();
            recommendations = medicineRepository.findTopRecommendedExcluding(ids, PageRequest.of(0, 4))
                    .stream().map(mapper::toMedicineDto).toList();
        } else {
            recommendations = medicineRepository.findTop4ByOrderBySoldQuantityDesc()
                    .stream().map(mapper::toMedicineDto).toList();
        }

        List<Medicine> allSample = new ArrayList<>(medicineRepository.findAll(PageRequest.of(0, 24)).getContent());
        Collections.shuffle(allSample);
        List<StorefrontDtos.MedicineDto> recentlyViewed = allSample.stream()
                .limit(6)
                .map(mapper::toMedicineDto)
                .toList();

        return new CartAndOrderDtos.CartResponse(
                itemDtos,
                subtotal,
                CART_DELIVERY_FEE,
                tax,
                total,
                cartItems.size(),
                recommendations,
                recentlyViewed
        );
    }

    @Transactional
    public long addToCart(Long userId, CartAndOrderDtos.AddToCartRequest req) {
        int qty = req.quantity() == null || req.quantity() < 1 ? 1 : req.quantity();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Medicine medicine = medicineRepository.findById(req.medicineId())
                .orElseThrow(() -> new ResourceNotFoundException("Medicine not found"));

        if (medicine.getStockQuantity() < qty) {
            throw new BadRequestException("Not enough stock available");
        }

        CartItem existing = cartItemRepository.findByUserIdAndMedicineId(userId, req.medicineId()).orElse(null);
        if (existing != null) {
            int nextQty = existing.getQuantity() + qty;
            if (nextQty > medicine.getStockQuantity()) {
                throw new BadRequestException("Not enough stock available");
            }
            existing.setQuantity(nextQty);
            cartItemRepository.save(existing);
        } else {
            CartItem item = new CartItem();
            item.setUser(user);
            item.setMedicine(medicine);
            item.setQuantity(qty);
            cartItemRepository.save(item);
        }

        return cartItemRepository.countByUserId(userId);
    }

    @Transactional
    public CartAndOrderDtos.CartResponse updateCartItem(Long userId, Long cartId, CartAndOrderDtos.UpdateCartRequest req) {
        CartItem item = cartItemRepository.findByIdAndUserId(cartId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found"));

        int currentQty = item.getQuantity();
        int newQty = currentQty;

        if ("increase".equalsIgnoreCase(req.action())) {
            if (currentQty >= item.getMedicine().getStockQuantity()) {
                throw new BadRequestException("Not enough stock available");
            }
            newQty = currentQty + 1;
        } else if ("decrease".equalsIgnoreCase(req.action())) {
            if (currentQty <= 1) {
                throw new BadRequestException("Quantity cannot be less than 1");
            }
            newQty = currentQty - 1;
        } else if (req.quantity() != null) {
            if (req.quantity() < 1) {
                throw new BadRequestException("Quantity cannot be less than 1");
            }
            if (req.quantity() > item.getMedicine().getStockQuantity()) {
                throw new BadRequestException("Not enough stock available");
            }
            newQty = req.quantity();
        } else {
            throw new BadRequestException("Invalid update action");
        }

        item.setQuantity(newQty);
        cartItemRepository.save(item);
        return getCart(userId);
    }

    @Transactional
    public CartAndOrderDtos.CartResponse removeCartItem(Long userId, Long cartId) {
        CartItem item = cartItemRepository.findByIdAndUserId(cartId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found"));
        cartItemRepository.delete(item);
        return getCart(userId);
    }

    @Transactional
    public void clearCart(Long userId) {
        cartItemRepository.deleteByUserId(userId);
    }
}

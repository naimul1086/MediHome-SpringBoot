package com.medihome.service;

import com.medihome.dto.CartAndOrderDtos;
import com.medihome.email.EmailService;
import com.medihome.entity.*;
import com.medihome.exception.BadRequestException;
import com.medihome.exception.ForbiddenException;
import com.medihome.exception.ResourceNotFoundException;
import com.medihome.mapper.MediHomeMapper;
import com.medihome.repository.*;
import com.medihome.util.NumberToWordsUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class OrderService {

    private static final BigDecimal TAX_RATE = new BigDecimal("0.05");

    private final UserRepository userRepository;
    private final MedicineRepository medicineRepository;
    private final CartItemRepository cartItemRepository;
    private final OrderRepository orderRepository;
    private final AllOrderRepository allOrderRepository;
    private final DbOrderRepository dbOrderRepository;
    private final PromoCodeRepository promoCodeRepository;
    private final UserPromoCodeRepository userPromoCodeRepository;
    private final CheckoutService checkoutService;
    private final EmailService emailService;
    private final MediHomeMapper mapper;

    public OrderService(
            UserRepository userRepository,
            MedicineRepository medicineRepository,
            CartItemRepository cartItemRepository,
            OrderRepository orderRepository,
            AllOrderRepository allOrderRepository,
            DbOrderRepository dbOrderRepository,
            PromoCodeRepository promoCodeRepository,
            UserPromoCodeRepository userPromoCodeRepository,
            CheckoutService checkoutService,
            EmailService emailService,
            MediHomeMapper mapper
    ) {
        this.userRepository = userRepository;
        this.medicineRepository = medicineRepository;
        this.cartItemRepository = cartItemRepository;
        this.orderRepository = orderRepository;
        this.allOrderRepository = allOrderRepository;
        this.dbOrderRepository = dbOrderRepository;
        this.promoCodeRepository = promoCodeRepository;
        this.userPromoCodeRepository = userPromoCodeRepository;
        this.checkoutService = checkoutService;
        this.emailService = emailService;
        this.mapper = mapper;
    }

    @Transactional
    public CartAndOrderDtos.PlaceOrderResponse placeOrder(Long userId, CartAndOrderDtos.PlaceOrderRequest req) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (req.items() == null || req.items().isEmpty()) {
            throw new BadRequestException("No items in order");
        }

        String fullAddress = req.address() + ", " + req.city() + ", " + req.postalCode();
        Map<String, BigDecimal> deliveryOptions = checkoutService.computeDeliveryOptions(fullAddress);
        String deliveryKey = req.deliveryOption() != null ? req.deliveryOption().toLowerCase() : "standard";
        BigDecimal deliveryFee = deliveryOptions.getOrDefault(deliveryKey, deliveryOptions.get("standard"));

        // Verify items & compute subtotal from authoritative medicine prices
        List<Medicine> medicinesToUpdate = new ArrayList<>();
        List<BigDecimal> unitPrices = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;

        for (CartAndOrderDtos.PlaceOrderItem item : req.items()) {
            Medicine med = medicineRepository.findById(item.id())
                    .orElseThrow(() -> new ResourceNotFoundException("Medicine not found: " + item.name()));
            if (med.getStockQuantity() < item.quantity()) {
                throw new BadRequestException("Not enough stock available for " + med.getName());
            }
            medicinesToUpdate.add(med);
            unitPrices.add(med.getPrice());
            subtotal = subtotal.add(med.getPrice().multiply(BigDecimal.valueOf(item.quantity())));
        }

        BigDecimal tax = subtotal.multiply(TAX_RATE).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAmount = subtotal.add(tax).add(deliveryFee);

        BigDecimal discount = BigDecimal.ZERO;
        PromoCode promo = null;
        if (req.promoCodeId() != null) {
            promo = promoCodeRepository.findById(req.promoCodeId()).orElse(null);
            if (promo != null && promo.isActive() && promo.getUsedCount() < promo.getMaxUses()
                    && !userPromoCodeRepository.existsByUserIdAndPromoCodeId(userId, promo.getId())) {
                discount = checkoutService.computeDiscount(promo, subtotal, deliveryFee);
                totalAmount = totalAmount.subtract(discount).max(BigDecimal.ZERO);
            } else {
                promo = null;
            }
        }

        String orderedBy = req.firstName().trim() + " " + req.lastName().trim();
        String paymentMethod = req.paymentMethod() != null && !req.paymentMethod().isBlank() ? req.paymentMethod() : "cod";
        String instructions = req.instructions() != null ? req.instructions() : "";

        List<Long> orderIds = new ArrayList<>();

        for (int i = 0; i < req.items().size(); i++) {
            CartAndOrderDtos.PlaceOrderItem item = req.items().get(i);
            Medicine med = medicinesToUpdate.get(i);
            BigDecimal unitPrice = unitPrices.get(i);
            BigDecimal linePrice = unitPrice.multiply(BigDecimal.valueOf(item.quantity())).setScale(2, RoundingMode.HALF_UP);

            Order o1 = new Order();
            populateOrderFields(o1, orderedBy, req.phone(), req.email(), fullAddress, med.getName(),
                    item.quantity(), unitPrice, linePrice, deliveryFee, discount, paymentMethod, instructions);
            orderRepository.save(o1);

            AllOrder o2 = new AllOrder();
            populateOrderFields(o2, orderedBy, req.phone(), req.email(), fullAddress, med.getName(),
                    item.quantity(), unitPrice, linePrice, deliveryFee, discount, paymentMethod, instructions);
            AllOrder savedAll = allOrderRepository.save(o2);

            DbOrder o3 = new DbOrder();
            populateOrderFields(o3, orderedBy, req.phone(), req.email(), fullAddress, med.getName(),
                    item.quantity(), unitPrice, linePrice, deliveryFee, discount, paymentMethod, instructions);
            DbOrder savedDb = dbOrderRepository.save(o3);

            orderIds.add(savedAll.getId());

            med.setStockQuantity(med.getStockQuantity() - item.quantity());
            med.setSoldQuantity(med.getSoldQuantity() + item.quantity());
            medicineRepository.save(med);
        }

        if (promo != null) {
            UserPromoCode usage = new UserPromoCode();
            usage.setUser(user);
            usage.setPromoCode(promo);
            userPromoCodeRepository.save(usage);

            promo.setUsedCount(promo.getUsedCount() + 1);
            promoCodeRepository.save(promo);
        }

        if ("cart".equalsIgnoreCase(req.source()) || req.source() == null) {
            cartItemRepository.deleteByUserId(userId);
        }

        emailService.sendOrderConfirmationEmail(req.email(), orderedBy, orderIds, totalAmount.setScale(2, RoundingMode.HALF_UP));

        String orderIdsParam = orderIds.stream().map(String::valueOf).collect(Collectors.joining(","));
        return new CartAndOrderDtos.PlaceOrderResponse(
                true,
                "Order placed successfully!",
                orderIds,
                orderIdsParam,
                totalAmount.setScale(2, RoundingMode.HALF_UP)
        );
    }

    public CartAndOrderDtos.OrderConfirmationResponse getOrderConfirmation(Long userId, String role, String orderIdsStr) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        List<Long> ids = parseOrderIds(orderIdsStr);

        List<AllOrder> orders = allOrderRepository.findByIdInOrderByIdDesc(ids);
        if (orders.isEmpty()) {
            throw new ResourceNotFoundException("Order not found");
        }
        if (!"admin".equalsIgnoreCase(role) && orders.stream().noneMatch(o -> user.getEmail().equalsIgnoreCase(o.getEmail()))) {
            throw new ForbiddenException("You do not have permission to view this order");
        }

        BigDecimal totalAmount = orders.stream()
                .map(AllOrder::getPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        return new CartAndOrderDtos.OrderConfirmationResponse(
                orders.stream().map(mapper::toOrderDto).toList(),
                totalAmount,
                orderIdsStr,
                mapper.toUserDto(user)
        );
    }

    public CartAndOrderDtos.InvoiceResponse getInvoice(Long userId, String role, String orderIdsStr) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        List<Long> ids = parseOrderIds(orderIdsStr);

        List<DbOrder> orders = dbOrderRepository.findByIdInOrderByIdDesc(ids);
        if (orders.isEmpty()) {
            throw new ResourceNotFoundException("Order not found");
        }
        if (!"admin".equalsIgnoreCase(role) && orders.stream().noneMatch(o -> user.getEmail().equalsIgnoreCase(o.getEmail()))) {
            throw new ForbiddenException("You do not have permission to view this invoice");
        }

        BigDecimal deliveryFee = BigDecimal.ZERO;
        for (DbOrder order : orders) {
            if (order.getAddress() != null && order.getAddress().toLowerCase().contains("dhaka")) {
                deliveryFee = deliveryFee.add(new BigDecimal("70.00"));
            } else {
                deliveryFee = deliveryFee.add(new BigDecimal("120.00"));
            }
        }

        BigDecimal subtotal = orders.stream()
                .map(DbOrder::getPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal discount = orders.stream()
                .map(o -> o.getDiscount() != null ? o.getDiscount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal taxAmount = subtotal.multiply(TAX_RATE).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAmount = subtotal.add(taxAmount).add(deliveryFee).subtract(discount).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);

        String estDelivery = orders.get(0).getCreatedAt() != null
                ? orders.get(0).getCreatedAt().plusDays(3).format(DateTimeFormatter.ofPattern("MMMM dd, yyyy"))
                : "";

        Map<String, String> companyInfo = new LinkedHashMap<>();
        companyInfo.put("name", "MediHome");
        companyInfo.put("address", "123 Healthcare Avenue, Dhaka 1205, Bangladesh");
        companyInfo.put("phone", "+880 1234 567890");
        companyInfo.put("email", "info@medihome.com");
        companyInfo.put("license", "DGDA PHARM-2024-0123");

        return new CartAndOrderDtos.InvoiceResponse(
                orders.stream().map(mapper::toOrderDto).toList(),
                subtotal,
                deliveryFee,
                discount,
                taxAmount,
                totalAmount,
                NumberToWordsUtil.toTakaString(totalAmount),
                orderIdsStr,
                estDelivery,
                mapper.toUserDto(user),
                companyInfo
        );
    }

    private void populateOrderFields(
            BaseOrderRecord record,
            String orderedBy,
            String phone,
            String email,
            String address,
            String product,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal price,
            BigDecimal deliveryCharge,
            BigDecimal discount,
            String paymentMethod,
            String specialInstruction
    ) {
        record.setOrderedBy(orderedBy);
        record.setPhone(phone);
        record.setEmail(email);
        record.setAddress(address);
        record.setProduct(product);
        record.setQuantity(quantity);
        record.setUnitPrice(unitPrice);
        record.setPrice(price);
        record.setDeliveryCharge(deliveryCharge);
        record.setDiscount(discount);
        record.setPaymentMethod(paymentMethod);
        record.setSpecialInstruction(specialInstruction);
        record.setStatus("Pending");
    }

    private List<Long> parseOrderIds(String orderIdsStr) {
        try {
            return Arrays.stream(orderIdsStr.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(Long::parseLong)
                    .toList();
        } catch (NumberFormatException e) {
            throw new BadRequestException("Invalid order ID");
        }
    }
}

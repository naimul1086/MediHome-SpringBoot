package com.medihome.service;

import com.medihome.dto.CustomerFeatureDtos;
import com.medihome.entity.*;
import com.medihome.exception.ResourceNotFoundException;
import com.medihome.mapper.MediHomeMapper;
import com.medihome.repository.*;
import com.medihome.storage.FileStorageService;
import com.medihome.validation.FileUploadValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Service
public class PrescriptionService {

    private final PrescriptionRepository prescriptionRepository;
    private final UserRepository userRepository;
    private final AllOrderRepository allOrderRepository;
    private final OrderRepository orderRepository;
    private final DbOrderRepository dbOrderRepository;
    private final FileUploadValidator fileValidator;
    private final FileStorageService fileStorageService;
    private final MediHomeMapper mapper;

    public PrescriptionService(
            PrescriptionRepository prescriptionRepository,
            UserRepository userRepository,
            AllOrderRepository allOrderRepository,
            OrderRepository orderRepository,
            DbOrderRepository dbOrderRepository,
            FileUploadValidator fileValidator,
            FileStorageService fileStorageService,
            MediHomeMapper mapper
    ) {
        this.prescriptionRepository = prescriptionRepository;
        this.userRepository = userRepository;
        this.allOrderRepository = allOrderRepository;
        this.orderRepository = orderRepository;
        this.dbOrderRepository = dbOrderRepository;
        this.fileValidator = fileValidator;
        this.fileStorageService = fileStorageService;
        this.mapper = mapper;
    }

    public List<CustomerFeatureDtos.PrescriptionDto> getUserPrescriptions(Long userId) {
        return prescriptionRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream().map(mapper::toPrescriptionDto).toList();
    }

    @Transactional
    public CustomerFeatureDtos.PrescriptionDto uploadPrescription(
            Long userId,
            String patientName,
            Integer patientAge,
            String patientPhone,
            String patientEmail,
            String patientAddress,
            String specialInstructions,
            MultipartFile file
    ) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        fileValidator.validatePrescriptionFile(file);
        String storedPath = fileStorageService.storePrescription(file);

        Prescription prescription = new Prescription();
        prescription.setUser(user);
        prescription.setPatientName(patientName);
        prescription.setPatientAge(patientAge);
        prescription.setPatientPhone(patientPhone);
        prescription.setPatientEmail(patientEmail);
        prescription.setPatientAddress(patientAddress);
        prescription.setSpecialInstructions(specialInstructions != null ? specialInstructions : "");
        prescription.setImagePath(storedPath);
        prescription.setStatus("Pending");

        return mapper.toPrescriptionDto(prescriptionRepository.save(prescription));
    }

    @Transactional
    public Map<String, Object> createOrderFromPrescription(
            Long userId,
            Long prescriptionId,
            CustomerFeatureDtos.CreateOrderFromPrescriptionRequest req
    ) {
        Prescription prescription = prescriptionRepository.findByIdAndUserId(prescriptionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Prescription not found"));

        String product = "Prescription Order #" + prescriptionId;
        BigDecimal price = BigDecimal.ZERO;

        AllOrder allOrder = new AllOrder();
        populatePrescriptionOrder(allOrder, req, product, price);
        AllOrder savedAll = allOrderRepository.save(allOrder);

        Order order = new Order();
        populatePrescriptionOrder(order, req, product, price);
        orderRepository.save(order);

        DbOrder dbOrder = new DbOrder();
        populatePrescriptionOrder(dbOrder, req, product, price);
        dbOrderRepository.save(dbOrder);

        prescription.setStatus("Order Created");
        prescriptionRepository.save(prescription);

        return Map.of(
                "success", true,
                "message", "Order created from prescription successfully!",
                "orderId", savedAll.getId()
        );
    }

    private void populatePrescriptionOrder(
            BaseOrderRecord record,
            CustomerFeatureDtos.CreateOrderFromPrescriptionRequest req,
            String product,
            BigDecimal price
    ) {
        record.setOrderedBy(req.patientName());
        record.setPhone(req.patientPhone());
        record.setEmail(req.patientEmail());
        record.setAddress(req.patientAddress());
        record.setProduct(product);
        record.setQuantity(1);
        record.setUnitPrice(price);
        record.setPrice(price);
        record.setDeliveryCharge(BigDecimal.ZERO);
        record.setDiscount(BigDecimal.ZERO);
        record.setPaymentMethod("Cash on Delivery");
        record.setSpecialInstruction(req.specialInstructions() != null ? req.specialInstructions() : "");
        record.setStatus("Pending");
    }
}

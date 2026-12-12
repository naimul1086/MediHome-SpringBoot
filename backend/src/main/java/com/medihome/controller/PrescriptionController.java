package com.medihome.controller;

import com.medihome.dto.CustomerFeatureDtos;
import com.medihome.security.MediHomeUserDetails;
import com.medihome.service.PrescriptionService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/prescriptions")
public class PrescriptionController {

    private final PrescriptionService prescriptionService;

    public PrescriptionController(PrescriptionService prescriptionService) {
        this.prescriptionService = prescriptionService;
    }

    @GetMapping
    public ResponseEntity<List<CustomerFeatureDtos.PrescriptionDto>> listUserPrescriptions(
            @AuthenticationPrincipal MediHomeUserDetails principal
    ) {
        return ResponseEntity.ok(prescriptionService.getUserPrescriptions(principal.getId()));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> upload(
            @AuthenticationPrincipal MediHomeUserDetails principal,
            @RequestParam String patientName,
            @RequestParam(required = false) Integer patientAge,
            @RequestParam(required = false) String patientPhone,
            @RequestParam(required = false) String patientEmail,
            @RequestParam(required = false) String patientAddress,
            @RequestParam(required = false) String specialInstructions,
            @RequestParam("prescriptionFile") MultipartFile file
    ) {
        CustomerFeatureDtos.PrescriptionDto dto = prescriptionService.uploadPrescription(
                principal.getId(), patientName, patientAge, patientPhone, patientEmail, patientAddress, specialInstructions, file
        );
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Prescription uploaded successfully! Our team will contact you soon.",
                "prescription", dto
        ));
    }

    @PostMapping("/{prescriptionId}/order")
    public ResponseEntity<Map<String, Object>> createOrder(
            @AuthenticationPrincipal MediHomeUserDetails principal,
            @PathVariable Long prescriptionId,
            @Valid @RequestBody CustomerFeatureDtos.CreateOrderFromPrescriptionRequest req
    ) {
        return ResponseEntity.ok(prescriptionService.createOrderFromPrescription(principal.getId(), prescriptionId, req));
    }
}

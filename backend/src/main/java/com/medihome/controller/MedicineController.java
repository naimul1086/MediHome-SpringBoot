package com.medihome.controller;

import com.medihome.dto.StorefrontDtos;
import com.medihome.service.MedicineService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/medicines")
public class MedicineController {

    private final MedicineService medicineService;

    public MedicineController(MedicineService medicineService) {
        this.medicineService = medicineService;
    }

    @GetMapping
    public ResponseEntity<StorefrontDtos.MedicinePageResponse> listMedicines(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String search,
            @RequestParam(name = "price_range", required = false, defaultValue = "all") String priceRange,
            @RequestParam(required = false, defaultValue = "all") String availability,
            @RequestParam(required = false, defaultValue = "all") String rating,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size
    ) {
        return ResponseEntity.ok(medicineService.listMedicines(category, search, priceRange, availability, rating, page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<StorefrontDtos.MedicineDetailsResponse> getDetails(@PathVariable Long id) {
        return ResponseEntity.ok(medicineService.getMedicineDetails(id));
    }
}

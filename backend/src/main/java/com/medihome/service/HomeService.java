package com.medihome.service;

import com.medihome.dto.StorefrontDtos;
import com.medihome.mapper.MediHomeMapper;
import com.medihome.repository.*;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class HomeService {

    private final MedicineRepository medicineRepository;
    private final ReviewRepository reviewRepository;
    private final UserRepository userRepository;
    private final AllOrderRepository allOrderRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final SettingsService settingsService;
    private final MediHomeMapper mapper;

    public HomeService(
            MedicineRepository medicineRepository,
            ReviewRepository reviewRepository,
            UserRepository userRepository,
            AllOrderRepository allOrderRepository,
            PrescriptionRepository prescriptionRepository,
            SettingsService settingsService,
            MediHomeMapper mapper
    ) {
        this.medicineRepository = medicineRepository;
        this.reviewRepository = reviewRepository;
        this.userRepository = userRepository;
        this.allOrderRepository = allOrderRepository;
        this.prescriptionRepository = prescriptionRepository;
        this.settingsService = settingsService;
        this.mapper = mapper;
    }

    public StorefrontDtos.HomeResponse getHomeData() {
        List<StorefrontDtos.MedicineDto> topProducts = medicineRepository.findTop4ByOrderBySoldQuantityDesc()
                .stream().map(mapper::toMedicineDto).toList();
        List<String> categories = medicineRepository.findDistinctCategories();
        List<StorefrontDtos.ReviewDto> reviews = reviewRepository.findTop3ByOrderByReviewDateDesc()
                .stream().map(mapper::toReviewDto).toList();

        return new StorefrontDtos.HomeResponse(
                topProducts,
                categories,
                reviews,
                userRepository.count(),
                medicineRepository.count(),
                allOrderRepository.count(),
                prescriptionRepository.count(),
                settingsService.getAllSettings()
        );
    }
}

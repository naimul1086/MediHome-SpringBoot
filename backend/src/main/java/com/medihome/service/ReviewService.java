package com.medihome.service;

import com.medihome.dto.CustomerFeatureDtos;
import com.medihome.dto.StorefrontDtos;
import com.medihome.entity.DbOrder;
import com.medihome.entity.Medicine;
import com.medihome.entity.Review;
import com.medihome.entity.User;
import com.medihome.exception.ResourceNotFoundException;
import com.medihome.mapper.MediHomeMapper;
import com.medihome.repository.DbOrderRepository;
import com.medihome.repository.MedicineRepository;
import com.medihome.repository.ReviewRepository;
import com.medihome.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final UserRepository userRepository;
    private final MedicineRepository medicineRepository;
    private final DbOrderRepository dbOrderRepository;
    private final MediHomeMapper mapper;

    public ReviewService(
            ReviewRepository reviewRepository,
            UserRepository userRepository,
            MedicineRepository medicineRepository,
            DbOrderRepository dbOrderRepository,
            MediHomeMapper mapper
    ) {
        this.reviewRepository = reviewRepository;
        this.userRepository = userRepository;
        this.medicineRepository = medicineRepository;
        this.dbOrderRepository = dbOrderRepository;
        this.mapper = mapper;
    }

    public List<StorefrontDtos.MedicineDto> getEligibleMedicines(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        List<DbOrder> orders = dbOrderRepository.findByEmailIgnoreCaseOrderByCreatedAtDesc(user.getEmail());

        Set<String> productNames = new LinkedHashSet<>();
        for (DbOrder o : orders) {
            if (o.getProduct() != null) productNames.add(o.getProduct());
        }

        List<StorefrontDtos.MedicineDto> result = new ArrayList<>();
        for (String name : productNames) {
            medicineRepository.findFirstByNameIgnoreCase(name)
                    .map(mapper::toMedicineDto)
                    .ifPresent(result::add);
        }
        return result;
    }

    @Transactional
    public StorefrontDtos.ReviewDto submitReview(Long userId, CustomerFeatureDtos.SubmitReviewRequest req) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Medicine medicine = medicineRepository.findById(req.medicineId())
                .orElseThrow(() -> new ResourceNotFoundException("Medicine not found"));

        Review review = new Review();
        review.setUser(user);
        review.setMedicine(medicine);
        review.setRatings(req.rating());
        review.setQuote(req.reviewText().trim());

        return mapper.toReviewDto(reviewRepository.save(review));
    }
}

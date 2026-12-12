package com.medihome.controller;

import com.medihome.dto.CustomerFeatureDtos;
import com.medihome.dto.StorefrontDtos;
import com.medihome.security.MediHomeUserDetails;
import com.medihome.service.ReviewService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reviews")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping("/eligible-medicines")
    public ResponseEntity<List<StorefrontDtos.MedicineDto>> eligibleMedicines(
            @AuthenticationPrincipal MediHomeUserDetails principal
    ) {
        return ResponseEntity.ok(reviewService.getEligibleMedicines(principal.getId()));
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> submitReview(
            @AuthenticationPrincipal MediHomeUserDetails principal,
            @Valid @RequestBody CustomerFeatureDtos.SubmitReviewRequest req
    ) {
        StorefrontDtos.ReviewDto review = reviewService.submitReview(principal.getId(), req);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Review submitted successfully!",
                "review", review
        ));
    }
}

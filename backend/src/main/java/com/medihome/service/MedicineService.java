package com.medihome.service;

import com.medihome.dto.StorefrontDtos;
import com.medihome.entity.Medicine;
import com.medihome.exception.ResourceNotFoundException;
import com.medihome.mapper.MediHomeMapper;
import com.medihome.repository.MedicineRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
public class MedicineService {

    private final MedicineRepository medicineRepository;
    private final MediHomeMapper mapper;

    public MedicineService(MedicineRepository medicineRepository, MediHomeMapper mapper) {
        this.medicineRepository = medicineRepository;
        this.mapper = mapper;
    }

    public StorefrontDtos.MedicinePageResponse listMedicines(
            String category,
            String search,
            String priceRange,
            String availability,
            String rating,
            int page,
            int size
    ) {
        int safePage = Math.max(1, page);
        int safeSize = size <= 0 ? 12 : size;

        Specification<Medicine> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (category != null && !category.isBlank() && !"all".equalsIgnoreCase(category.trim())) {
                predicates.add(cb.equal(cb.lower(root.get("category")), category.trim().toLowerCase()));
            }
            if (search != null && !search.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("name")), "%" + search.trim().toLowerCase() + "%"));
            }
            if (priceRange != null && !"all".equalsIgnoreCase(priceRange)) {
                switch (priceRange) {
                    case "under100" -> predicates.add(cb.lessThan(root.get("price"), BigDecimal.valueOf(100)));
                    case "100to300" -> predicates.add(cb.between(root.get("price"), BigDecimal.valueOf(100), BigDecimal.valueOf(300)));
                    case "300to500" -> predicates.add(cb.between(root.get("price"), BigDecimal.valueOf(300), BigDecimal.valueOf(500)));
                    case "over500" -> predicates.add(cb.greaterThan(root.get("price"), BigDecimal.valueOf(500)));
                    default -> {}
                }
            }
            if (availability != null && !"all".equalsIgnoreCase(availability)) {
                switch (availability) {
                    case "in_stock" -> predicates.add(cb.greaterThan(root.get("stockQuantity"), 10));
                    case "low_stock" -> predicates.add(cb.and(
                            cb.greaterThan(root.get("stockQuantity"), 0),
                            cb.lessThanOrEqualTo(root.get("stockQuantity"), 10)
                    ));
                    case "out_of_stock" -> predicates.add(cb.equal(root.get("stockQuantity"), 0));
                    default -> {}
                }
            }
            if (rating != null && !"all".equalsIgnoreCase(rating) && !rating.isBlank()) {
                try {
                    BigDecimal minRating = new BigDecimal(rating.trim());
                    predicates.add(cb.greaterThanOrEqualTo(root.get("ratings"), minRating));
                } catch (NumberFormatException ignored) {}
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<Medicine> pageResult = medicineRepository.findAll(
                spec,
                PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.ASC, "id"))
        );

        List<StorefrontDtos.MedicineDto> items = pageResult.getContent().stream().map(mapper::toMedicineDto).toList();
        List<String> categories = medicineRepository.findDistinctCategories();

        return new StorefrontDtos.MedicinePageResponse(
                items,
                categories,
                category,
                search == null ? "" : search,
                priceRange == null ? "all" : priceRange,
                availability == null ? "all" : availability,
                rating == null ? "all" : rating,
                safePage,
                Math.max(1, pageResult.getTotalPages()),
                pageResult.getTotalElements()
        );
    }

    public StorefrontDtos.MedicineDetailsResponse getMedicineDetails(Long id) {
        Medicine medicine = medicineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Medicine not found"));

        List<Medicine> recommended = new ArrayList<>();
        if (medicine.getCategory() != null && !medicine.getCategory().isBlank()) {
            List<Medicine> sameCat = new ArrayList<>(medicineRepository.findByCategoryIgnoreCaseAndIdNot(medicine.getCategory(), id));
            Collections.shuffle(sameCat);
            for (int i = 0; i < Math.min(4, sameCat.size()); i++) {
                recommended.add(sameCat.get(i));
            }
        }

        if (recommended.size() < 4) {
            List<Long> excludeIds = new ArrayList<>();
            excludeIds.add(id);
            recommended.forEach(m -> excludeIds.add(m.getId()));
            List<Medicine> fallback = new ArrayList<>(medicineRepository.findByIdNotIn(excludeIds, PageRequest.of(0, 20)));
            Collections.shuffle(fallback);
            for (int i = 0; i < Math.min(4 - recommended.size(), fallback.size()); i++) {
                recommended.add(fallback.get(i));
            }
        }

        return new StorefrontDtos.MedicineDetailsResponse(
                mapper.toMedicineDto(medicine),
                recommended.stream().map(mapper::toMedicineDto).toList()
        );
    }
}

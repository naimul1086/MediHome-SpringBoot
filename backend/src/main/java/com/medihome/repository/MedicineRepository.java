package com.medihome.repository;

import com.medihome.entity.Medicine;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface MedicineRepository extends JpaRepository<Medicine, Long>, JpaSpecificationExecutor<Medicine> {

    List<Medicine> findTop4ByOrderBySoldQuantityDesc();

    @Query("SELECT DISTINCT m.category FROM Medicine m ORDER BY m.category ASC")
    List<String> findDistinctCategories();

    List<Medicine> findByCategoryIgnoreCaseAndIdNot(String category, Long id);

    List<Medicine> findByIdNotIn(List<Long> ids, Pageable pageable);

    Optional<Medicine> findFirstByNameIgnoreCase(String name);

    @Query("SELECT m FROM Medicine m WHERE m.id NOT IN :ids ORDER BY m.soldQuantity DESC")
    List<Medicine> findTopRecommendedExcluding(List<Long> ids, Pageable pageable);
}

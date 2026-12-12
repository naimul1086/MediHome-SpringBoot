package com.medihome.repository;

import com.medihome.entity.PromoCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Optional;

public interface PromoCodeRepository extends JpaRepository<PromoCode, Long> {

    @Query("""
        SELECT p FROM PromoCode p
        WHERE UPPER(p.code) = UPPER(:code)
          AND p.active = true
          AND p.validFrom <= :today
          AND p.validUntil >= :today
          AND p.usedCount < p.maxUses
    """)
    Optional<PromoCode> findValidPromoCode(String code, LocalDate today);
}

package com.medihome.repository;

import com.medihome.entity.UserPromoCode;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserPromoCodeRepository extends JpaRepository<UserPromoCode, Long> {
    boolean existsByUserIdAndPromoCodeId(Long userId, Long promoCodeId);
}

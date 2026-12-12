package com.medihome.repository;

import com.medihome.entity.DbOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface DbOrderRepository extends JpaRepository<DbOrder, Long> {
    List<DbOrder> findTop5ByEmailIgnoreCaseOrderByCreatedAtDesc(String email);
    List<DbOrder> findByEmailIgnoreCaseOrderByCreatedAtDesc(String email);
    Optional<DbOrder> findFirstByEmailIgnoreCaseOrderByCreatedAtDesc(String email);
    List<DbOrder> findByIdInOrderByIdDesc(List<Long> ids);
    long countByEmailIgnoreCase(String email);

    @Query("SELECT COALESCE(SUM(o.price), 0) FROM DbOrder o WHERE LOWER(o.email) = LOWER(:email)")
    BigDecimal sumPriceByEmail(String email);
}

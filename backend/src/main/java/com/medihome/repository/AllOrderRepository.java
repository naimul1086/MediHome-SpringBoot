package com.medihome.repository;

import com.medihome.entity.AllOrder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.List;

public interface AllOrderRepository extends JpaRepository<AllOrder, Long> {

    List<AllOrder> findByIdInOrderByIdDesc(List<Long> ids);

    List<AllOrder> findTop5ByOrderByCreatedAtDesc();

    List<AllOrder> findTop5ByStatusInOrderByCreatedAtDesc(List<String> statuses);

    Page<AllOrder> findAllByOrderByCreatedAtDesc(Pageable pageable);

    List<AllOrder> findAllByOrderByCreatedAtDesc();

    @Query("SELECT COALESCE(SUM(o.price), 0) FROM AllOrder o")
    BigDecimal sumTotalSales();
}

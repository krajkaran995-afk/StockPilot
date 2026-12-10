package com.stockpilot.inventory;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {
    Page<StockMovement> findAllByOrderByCreatedAtDesc(Pageable pageable);
    @Query("select m from StockMovement m join fetch m.product join fetch m.actor " +
           "where lower(m.product.name) like lower(concat('%', :search, '%')) " +
           "or lower(m.product.sku) like lower(concat('%', :search, '%')) " +
           "or lower(m.reason) like lower(concat('%', :search, '%')) " +
           "order by m.createdAt desc")
    Page<StockMovement> search(@Param("search") String search, Pageable pageable);
}

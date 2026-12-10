package com.stockpilot.catalog;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long> {
    @EntityGraph(attributePaths = {"category", "supplier"})
    Page<Product> findBySupplier_Id(Long supplierId, Pageable pageable);
    @EntityGraph(attributePaths = {"category", "supplier"})
    @Query(value = "select p from Product p where " +
           "(:search is null or lower(p.name) like lower(concat('%', :search, '%')) or lower(p.sku) like lower(concat('%', :search, '%'))) " +
           "and (:active is null or p.active = :active) " +
           "and (:categoryId is null or p.category.id = :categoryId) " +
           "and (:supplierId is null or p.supplier.id = :supplierId) " +
           "and (:stockStatus is null or (:stockStatus = 'LOW' and p.active = true and p.quantityOnHand <= p.reorderThreshold) " +
           "or (:stockStatus = 'OUT' and p.active = true and p.quantityOnHand = 0) " +
           "or (:stockStatus = 'IN_STOCK' and p.active = true and p.quantityOnHand > 0))",
           countQuery = "select count(p) from Product p where " +
           "(:search is null or lower(p.name) like lower(concat('%', :search, '%')) or lower(p.sku) like lower(concat('%', :search, '%'))) " +
           "and (:active is null or p.active = :active) " +
           "and (:categoryId is null or p.category.id = :categoryId) " +
           "and (:supplierId is null or p.supplier.id = :supplierId) " +
           "and (:stockStatus is null or (:stockStatus = 'LOW' and p.active = true and p.quantityOnHand <= p.reorderThreshold) " +
           "or (:stockStatus = 'OUT' and p.active = true and p.quantityOnHand = 0) " +
           "or (:stockStatus = 'IN_STOCK' and p.active = true and p.quantityOnHand > 0))")
    Page<Product> search(@Param("search") String search, @Param("active") Boolean active,
                         @Param("categoryId") Long categoryId, @Param("supplierId") Long supplierId,
                         @Param("stockStatus") String stockStatus, Pageable pageable);

    @EntityGraph(attributePaths = {"category", "supplier"})
    @Query("select p from Product p where p.id = :id")
    Optional<Product> findDetailedById(@Param("id") Long id);

    @EntityGraph(attributePaths = {"category", "supplier"})
    @Query("select p from Product p order by p.sku")
    java.util.List<Product> findAllForExport();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);

    boolean existsBySkuIgnoreCase(String sku);
    long countByActiveTrue();
    @Query("select count(p) from Product p where p.active = true and p.quantityOnHand <= p.reorderThreshold")
    long countLowStock();
    @Query("select p from Product p join fetch p.category where p.active = true and p.quantityOnHand <= p.reorderThreshold order by p.quantityOnHand asc")
    java.util.List<Product> findLowStock();
    @Query("select coalesce(sum(p.costPrice * p.quantityOnHand), 0) from Product p where p.active = true")
    java.math.BigDecimal inventoryValue();
    @Query("select coalesce(sum(p.quantityOnHand), 0) from Product p where p.active = true")
    long totalStockQuantity();
    @Query("select count(p) from Product p where p.active = true and p.quantityOnHand = 0")
    long countOutOfStock();
    @Query("select p.category.name, count(p) from Product p where p.active = true group by p.category.name order by count(p) desc")
    java.util.List<Object[]> categoryDistribution();
}

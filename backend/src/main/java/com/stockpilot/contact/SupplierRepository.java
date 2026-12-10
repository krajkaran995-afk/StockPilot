package com.stockpilot.contact;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {
    @org.springframework.data.jpa.repository.Query(value = "select s from Supplier s where (:search is null or lower(s.name) like lower(concat('%', :search, '%')) or lower(coalesce(s.contactPerson, '')) like lower(concat('%', :search, '%')) or lower(coalesce(s.email, '')) like lower(concat('%', :search, '%'))) and (:active is null or s.active = :active)", countQuery = "select count(s) from Supplier s where (:search is null or lower(s.name) like lower(concat('%', :search, '%')) or lower(coalesce(s.contactPerson, '')) like lower(concat('%', :search, '%')) or lower(coalesce(s.email, '')) like lower(concat('%', :search, '%'))) and (:active is null or s.active = :active)")
    Page<Supplier> searchSuppliers(@org.springframework.data.repository.query.Param("search") String search,
                                   @org.springframework.data.repository.query.Param("active") Boolean active, Pageable pageable);
    long countByActiveTrue();
}

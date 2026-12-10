package com.stockpilot.contact;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
    Page<Customer> findByNameContainingIgnoreCase(String name, Pageable pageable);
    long countByActiveTrue();
    @Query("select c from Customer c where (:search is null or lower(c.name) like lower(concat('%', :search, '%')) or lower(c.email) like lower(concat('%', :search, '%'))) and (:active is null or c.active = :active)")
    Page<Customer> search(@Param("search") String search, @Param("active") Boolean active, Pageable pageable);
}

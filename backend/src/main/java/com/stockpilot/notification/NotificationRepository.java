package com.stockpilot.notification;

import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    boolean existsByProductIdAndResolvedFalse(Long productId);
    Optional<Notification> findFirstByProductIdAndResolvedFalseOrderByCreatedAtDesc(Long productId);
    @org.springframework.data.jpa.repository.Query(
            value = "select n from Notification n left join n.user u where " +
                    "u.id = :userId or (u is null and n.audience in :audiences)",
            countQuery = "select count(n) from Notification n left join n.user u where " +
                    "u.id = :userId or (u is null and n.audience in :audiences)")
    Page<Notification> findVisible(@org.springframework.data.repository.query.Param("userId") Long userId,
                                   @org.springframework.data.repository.query.Param("audiences") Set<NotificationAudience> audiences,
                                   Pageable pageable);

}

package com.stockpilot.notification;

import com.stockpilot.catalog.Product;
import com.stockpilot.security.RbacService;
import com.stockpilot.user.UserEntity;
import com.stockpilot.user.UserRepository;
import jakarta.transaction.Transactional;
import java.util.Set;
import org.springframework.security.core.Authentication;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class NotificationService {
    private final NotificationRepository notifications;
    private final UserRepository users;
    private final RbacService rbac;
    public NotificationService(NotificationRepository notifications, UserRepository users, RbacService rbac) {
        this.notifications = notifications; this.users = users; this.rbac = rbac;
    }

    @Transactional
    public void evaluate(Product product) {
        boolean low = product.isActive() && product.getQuantityOnHand() <= product.getReorderThreshold();
        var unresolved = notifications.findFirstByProductIdAndResolvedFalseOrderByCreatedAtDesc(product.getId());
        if (low && unresolved.isEmpty()) {
            notifications.save(new Notification(product, product.getName() + " is at or below its reorder threshold."));
        } else if (!low) {
            unresolved.ifPresent(Notification::resolve);
        }
    }

    @Transactional
    public Page<NotificationResponse> list(Pageable pageable, Authentication authentication) {
        UserEntity user = currentUser(authentication);
        Set<NotificationAudience> audiences = rbac.visibleNotificationAudiences(authentication);
        return notifications.findVisible(user.getId(), audiences, PageRequest.of(pageable.getPageNumber(),
                Math.min(pageable.getPageSize(), 100), pageable.getSort())).map(NotificationResponse::from);
    }

    @Transactional
    public NotificationResponse resolve(Long id, Authentication authentication) {
        UserEntity user = currentUser(authentication);
        Set<NotificationAudience> audiences = rbac.visibleNotificationAudiences(authentication);
        Notification notification = notifications.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found."));
        boolean personal = notification.getUser() != null && notification.getUser().getId().equals(user.getId());
        boolean shared = notification.getUser() == null && audiences.contains(notification.getAudience());
        if (!personal && !shared) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found.");
        }
        notification.resolve();
        return NotificationResponse.from(notification);
    }

    private UserEntity currentUser(Authentication authentication) {
        return users.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found."));
    }

    public record NotificationResponse(Long id, Long productId, String message, String audience,
                                       boolean resolved, java.time.Instant createdAt) {
        static NotificationResponse from(Notification notification) {
            return new NotificationResponse(notification.getId(), notification.getProduct() == null ? null : notification.getProduct().getId(),
                    notification.getMessage(), notification.getUser() == null ? notification.getAudience().name() : "PERSONAL",
                    notification.isResolved(), notification.getCreatedAt());
        }
    }
}

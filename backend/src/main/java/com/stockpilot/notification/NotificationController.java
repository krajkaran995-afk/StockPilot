package com.stockpilot.notification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
@PreAuthorize("@rbac.canManageNotifications(authentication)")
public class NotificationController {
    private final NotificationService notifications;
    public NotificationController(NotificationService notifications) { this.notifications = notifications; }
    @GetMapping
    Page<NotificationService.NotificationResponse> list(Pageable pageable, Authentication authentication) {
        return notifications.list(pageable, authentication);
    }
    @PatchMapping("/{id}/resolve")
    @PreAuthorize("@rbac.canManageNotifications(authentication)")
    NotificationService.NotificationResponse resolve(@PathVariable Long id, Authentication authentication) {
        return notifications.resolve(id, authentication);
    }
}

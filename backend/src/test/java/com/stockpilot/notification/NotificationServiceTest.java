package com.stockpilot.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stockpilot.security.RbacService;
import com.stockpilot.user.UserEntity;
import com.stockpilot.user.UserRepository;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.server.ResponseStatusException;

class NotificationServiceTest {
    private final NotificationRepository notifications = mock(NotificationRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final NotificationService service = new NotificationService(notifications, users, new RbacService());

    @Test
    void inventoryUserSeesOnlyOperationalAndAllAudienceAlerts() {
        UserEntity user = mock(UserEntity.class);
        when(user.getId()).thenReturn(12L);
        when(users.findByEmailIgnoreCase("inventory@example.com")).thenReturn(Optional.of(user));
        var authentication = authentication("inventory@example.com", "INVENTORY_STAFF");
        var pageable = PageRequest.of(0, 20);
        when(notifications.findVisible(12L,
                Set.of(NotificationAudience.OPERATIONS, NotificationAudience.ALL), pageable))
                .thenReturn(Page.empty(pageable));

        Page<NotificationService.NotificationResponse> result = service.list(pageable, authentication);

        assertEquals(0, result.getTotalElements());
        verify(notifications).findVisible(12L,
                Set.of(NotificationAudience.OPERATIONS, NotificationAudience.ALL), pageable);
    }

    @Test
    void userCannotResolveAnAlertOutsideTheirAudience() {
        UserEntity user = mock(UserEntity.class);
        when(user.getId()).thenReturn(12L);
        when(users.findByEmailIgnoreCase("inventory@example.com")).thenReturn(Optional.of(user));
        Notification notification = mock(Notification.class);
        when(notification.getUser()).thenReturn(null);
        when(notification.getAudience()).thenReturn(NotificationAudience.SALES);
        when(notifications.findById(6L)).thenReturn(Optional.of(notification));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.resolve(6L, authentication("inventory@example.com", "INVENTORY_STAFF")));

        assertEquals(404, error.getStatusCode().value());
        verify(notification, never()).resolve();
    }

    private UsernamePasswordAuthenticationToken authentication(String email, String role) {
        return new UsernamePasswordAuthenticationToken(
                email, null, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }
}

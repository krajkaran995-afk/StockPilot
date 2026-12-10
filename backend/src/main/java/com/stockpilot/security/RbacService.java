package com.stockpilot.security;

import com.stockpilot.notification.NotificationAudience;
import java.util.Collection;
import java.util.Set;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;

@Service("rbac")
public class RbacService {
    public boolean isAdmin(Authentication authentication) {
        return hasRole(authentication, "ROLE_ADMIN");
    }

    public boolean canManageUsers(Authentication authentication) {
        return isAdmin(authentication);
    }

    public boolean canManageCatalog(Authentication authentication) {
        return hasAnyRole(authentication, "ROLE_ADMIN", "ROLE_MANAGER");
    }

    public boolean canManageProducts(Authentication authentication) {
        return hasAnyRole(authentication, "ROLE_ADMIN", "ROLE_MANAGER");
    }

    public boolean canViewProductListing(Authentication authentication, Boolean active) {
        if (Boolean.FALSE.equals(active)) return canManageProducts(authentication);
        return hasAnyRole(authentication, "ROLE_ADMIN", "ROLE_MANAGER", "ROLE_INVENTORY_STAFF", "ROLE_SALES_STAFF");
    }

    public boolean canViewProductDetails(Authentication authentication, boolean active) {
        return active || canManageProducts(authentication);
    }

    public boolean canViewProductCosts(Authentication authentication) {
        return canManageProducts(authentication);
    }

    public boolean canManageSuppliers(Authentication authentication) {
        return hasAnyRole(authentication, "ROLE_ADMIN", "ROLE_MANAGER");
    }

    public boolean canViewSuppliers(Authentication authentication) {
        return hasAnyRole(authentication, "ROLE_ADMIN", "ROLE_MANAGER", "ROLE_INVENTORY_STAFF");
    }

    public boolean canManageCustomers(Authentication authentication) {
        return hasAnyRole(authentication, "ROLE_ADMIN", "ROLE_MANAGER", "ROLE_SALES_STAFF");
    }

    public boolean canViewCustomers(Authentication authentication) {
        return hasAnyRole(authentication, "ROLE_ADMIN", "ROLE_MANAGER", "ROLE_SALES_STAFF");
    }

    public boolean canManagePurchaseOrders(Authentication authentication) {
        return hasAnyRole(authentication, "ROLE_ADMIN", "ROLE_MANAGER");
    }

    public boolean canReceivePurchaseOrders(Authentication authentication) {
        return hasAnyRole(authentication, "ROLE_ADMIN", "ROLE_MANAGER", "ROLE_INVENTORY_STAFF");
    }

    public boolean canApprovePurchaseOrders(Authentication authentication) {
        return hasAnyRole(authentication, "ROLE_ADMIN", "ROLE_MANAGER");
    }

    public boolean canManageSalesOrders(Authentication authentication) {
        return hasAnyRole(authentication, "ROLE_ADMIN", "ROLE_MANAGER", "ROLE_SALES_STAFF");
    }

    public boolean canApproveSalesOrders(Authentication authentication) {
        return hasAnyRole(authentication, "ROLE_ADMIN", "ROLE_MANAGER");
    }

    public boolean canFulfillSalesOrders(Authentication authentication) {
        return hasAnyRole(authentication, "ROLE_ADMIN", "ROLE_MANAGER", "ROLE_INVENTORY_STAFF");
    }

    public boolean canViewSalesAnalytics(Authentication authentication) {
        return canManageSalesOrders(authentication);
    }

    public boolean canManageInventory(Authentication authentication) {
        return hasAnyRole(authentication, "ROLE_ADMIN", "ROLE_MANAGER", "ROLE_INVENTORY_STAFF");
    }

    public boolean canManageInvoices(Authentication authentication) {
        return hasAnyRole(authentication, "ROLE_ADMIN", "ROLE_MANAGER", "ROLE_SALES_STAFF");
    }

    public boolean canReversePayments(Authentication authentication) {
        return hasAnyRole(authentication, "ROLE_ADMIN", "ROLE_MANAGER");
    }

    public boolean canViewFinancialReports(Authentication authentication) {
        return hasAnyRole(authentication, "ROLE_ADMIN", "ROLE_MANAGER", "ROLE_SALES_STAFF");
    }

    public boolean canViewReports(Authentication authentication) {
        return hasAnyRole(authentication, "ROLE_ADMIN", "ROLE_MANAGER", "ROLE_INVENTORY_STAFF", "ROLE_SALES_STAFF");
    }

    public boolean canAccessAi(Authentication authentication) {
        return hasAnyRole(authentication, "ROLE_ADMIN", "ROLE_MANAGER");
    }

    public boolean canManageSettings(Authentication authentication) {
        return isAdmin(authentication);
    }

    public boolean canViewAuditLogs(Authentication authentication) {
        return isAdmin(authentication);
    }

    public boolean canManageNotifications(Authentication authentication) {
        return hasAnyRole(authentication, "ROLE_ADMIN", "ROLE_MANAGER", "ROLE_INVENTORY_STAFF", "ROLE_SALES_STAFF");
    }

    public Set<NotificationAudience> visibleNotificationAudiences(Authentication authentication) {
        if (hasAnyRole(authentication, "ROLE_ADMIN", "ROLE_MANAGER")) {
            return Set.of(NotificationAudience.OPERATIONS, NotificationAudience.SALES,
                    NotificationAudience.MANAGEMENT, NotificationAudience.ALL);
        }
        if (hasRole(authentication, "ROLE_INVENTORY_STAFF")) {
            return Set.of(NotificationAudience.OPERATIONS, NotificationAudience.ALL);
        }
        if (hasRole(authentication, "ROLE_SALES_STAFF")) {
            return Set.of(NotificationAudience.SALES, NotificationAudience.ALL);
        }
        return Set.of();
    }

    private boolean hasRole(Authentication authentication, String role) {
        return authentication != null && authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(role::equals);
    }

    private boolean hasAnyRole(Authentication authentication, String... roles) {
        if (authentication == null) return false;
        Collection<? extends GrantedAuthority> authorities = authentication.getAuthorities();
        for (String role : roles) {
            if (authorities.stream().map(GrantedAuthority::getAuthority).anyMatch(role::equals)) return true;
        }
        return false;
    }
}

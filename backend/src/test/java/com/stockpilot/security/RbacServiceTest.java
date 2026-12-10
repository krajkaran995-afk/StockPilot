package com.stockpilot.security;

import com.stockpilot.notification.NotificationAudience;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RbacServiceTest {
    private final RbacService rbac = new RbacService();

    private UsernamePasswordAuthenticationToken authentication(String role) {
        return new UsernamePasswordAuthenticationToken(
                "user@example.com", null, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }

    @Test
    void managerCanManageOperationsButNotUsersOrSettings() {
        var manager = authentication("MANAGER");
        assertTrue(rbac.canManageCatalog(manager));
        assertTrue(rbac.canManagePurchaseOrders(manager));
        assertTrue(rbac.canApprovePurchaseOrders(manager));
        assertTrue(rbac.canReceivePurchaseOrders(manager));
        assertTrue(rbac.canManageSalesOrders(manager));
        assertTrue(rbac.canManageInvoices(manager));
        assertTrue(rbac.canReversePayments(manager));
        assertTrue(rbac.canViewFinancialReports(manager));
        assertTrue(rbac.canAccessAi(manager));
        assertTrue(rbac.canFulfillSalesOrders(manager));
        assertTrue(rbac.canViewSalesAnalytics(manager));
        assertFalse(rbac.canManageUsers(manager));
        assertFalse(rbac.canManageSettings(manager));
        assertFalse(rbac.canViewAuditLogs(manager));
    }

    @Test
    void inventoryStaffHasViewAndInventoryAccessButNotSalesOrPurchasingCatalogWrites() {
        var inventory = authentication("INVENTORY_STAFF");
        assertTrue(rbac.canManageInventory(inventory));
        assertFalse(rbac.canManagePurchaseOrders(inventory));
        assertTrue(rbac.canReceivePurchaseOrders(inventory));
        assertFalse(rbac.canApprovePurchaseOrders(inventory));
        assertTrue(rbac.canViewReports(inventory));
        assertFalse(rbac.canManageCatalog(inventory));
        assertFalse(rbac.canManageProducts(inventory));
        assertFalse(rbac.canManageSalesOrders(inventory));
        assertFalse(rbac.canManageInvoices(inventory));
        assertFalse(rbac.canViewFinancialReports(inventory));
        assertFalse(rbac.canReversePayments(inventory));
        assertFalse(rbac.canManageUsers(inventory));
        assertTrue(rbac.canFulfillSalesOrders(inventory));
        assertFalse(rbac.canManageSalesOrders(inventory));
        assertFalse(rbac.canViewSalesAnalytics(inventory));
    }

    @Test
    void inventoryStaffCannotManageSalesOrInvoices() {
        var inventory = authentication("INVENTORY_STAFF");
        assertTrue(rbac.canManageInventory(inventory));
        assertFalse(rbac.canManagePurchaseOrders(inventory));
        assertTrue(rbac.canReceivePurchaseOrders(inventory));
        assertFalse(rbac.canManageSalesOrders(inventory));
        assertFalse(rbac.canManageInvoices(inventory));
        assertFalse(rbac.canManageUsers(inventory));
    }

    @Test
    void salesStaffCannotManagePurchasesInventoryOrSuppliers() {
        var sales = authentication("SALES_STAFF");
        assertTrue(rbac.canManageSalesOrders(sales));
        assertTrue(rbac.canManageCustomers(sales));
        assertTrue(rbac.canManageInvoices(sales));
        assertTrue(rbac.canViewFinancialReports(sales));
        assertFalse(rbac.canReversePayments(sales));
        assertFalse(rbac.canManagePurchaseOrders(sales));
        assertFalse(rbac.canReceivePurchaseOrders(sales));
        assertFalse(rbac.canApprovePurchaseOrders(sales));
        assertFalse(rbac.canManageInventory(sales));
        assertFalse(rbac.canManageSuppliers(sales));
        assertFalse(rbac.canFulfillSalesOrders(sales));
        assertTrue(rbac.canViewSalesAnalytics(sales));
    }

    @Test
    void productAndInventoryPermissionsMatchAllFourRoles() {
        var admin = authentication("ADMIN");
        var manager = authentication("MANAGER");
        var inventory = authentication("INVENTORY_STAFF");
        var sales = authentication("SALES_STAFF");

        assertTrue(rbac.canManageProducts(admin));
        assertTrue(rbac.canApproveSalesOrders(admin));
        assertTrue(rbac.canManageProducts(manager));
        assertFalse(rbac.canManageProducts(inventory));
        assertFalse(rbac.canManageProducts(sales));
        assertTrue(rbac.canManageInventory(admin));
        assertTrue(rbac.canManageInventory(manager));
        assertTrue(rbac.canManageInventory(inventory));
        assertFalse(rbac.canManageInventory(sales));
        assertTrue(rbac.canViewReports(inventory));
        assertTrue(rbac.canViewReports(sales));
        assertTrue(rbac.canViewProductListing(sales, true));
        assertFalse(rbac.canViewProductListing(sales, false));
        assertTrue(rbac.canViewProductListing(sales, null));
        assertTrue(rbac.canViewProductListing(inventory, null));
        assertFalse(rbac.canViewProductListing(inventory, false));
        assertTrue(rbac.canViewProductDetails(inventory, true));
        assertFalse(rbac.canViewProductDetails(sales, false));
        assertTrue(rbac.canViewProductCosts(manager));
        assertFalse(rbac.canViewProductCosts(inventory));
        assertFalse(rbac.canViewProductCosts(sales));
    }

    @Test
    void notificationAudiencesAreScopedByRole() {
        assertEquals(Set.of(NotificationAudience.OPERATIONS, NotificationAudience.SALES,
                        NotificationAudience.MANAGEMENT, NotificationAudience.ALL),
                rbac.visibleNotificationAudiences(authentication("ADMIN")));
        assertEquals(Set.of(NotificationAudience.OPERATIONS, NotificationAudience.ALL),
                rbac.visibleNotificationAudiences(authentication("INVENTORY_STAFF")));
        assertEquals(Set.of(NotificationAudience.SALES, NotificationAudience.ALL),
                rbac.visibleNotificationAudiences(authentication("SALES_STAFF")));
    }
}

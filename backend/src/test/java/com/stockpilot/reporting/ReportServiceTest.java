package com.stockpilot.reporting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.stockpilot.catalog.ProductRepository;
import com.stockpilot.contact.CustomerRepository;
import com.stockpilot.contact.SupplierRepository;
import com.stockpilot.orders.CustomerReturnRepository;
import com.stockpilot.orders.PurchaseOrderRepository;
import com.stockpilot.orders.SalesOrderRepository;
import com.stockpilot.orders.SupplierReturnRepository;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {
    @Mock ProductRepository products;
    @Mock SupplierRepository suppliers;
    @Mock PurchaseOrderRepository purchases;
    @Mock SalesOrderRepository sales;
    @Mock CustomerRepository customers;
    @Mock CustomerReturnRepository returns;
    @Mock SupplierReturnRepository supplierReturns;
    @InjectMocks ReportService reports;

    @Test
    void hidesSalesAndPurchaseDataForInventoryOnlyDashboard() {
        when(products.categoryDistribution()).thenReturn(List.of());
        when(products.countOutOfStock()).thenReturn(0L);
        when(products.totalStockQuantity()).thenReturn(0L);
        when(products.countByActiveTrue()).thenReturn(0L);
        when(products.countLowStock()).thenReturn(0L);
        when(products.findLowStock()).thenReturn(List.of());
        when(customers.countByActiveTrue()).thenReturn(0L);

        ReportService.Dashboard dashboard = reports.dashboard(30, false, false);

        assertEquals(BigDecimal.ZERO, dashboard.salesTotal());
        assertEquals(BigDecimal.ZERO, dashboard.purchaseTotal());
        assertEquals(0, dashboard.pendingSales());
        assertEquals(List.of(), dashboard.salesSeries());
        assertEquals(List.of(), dashboard.orderStatusDistribution());
        assertEquals(List.of(), dashboard.recentOrders());
        verifyNoInteractions(sales, purchases);
        verify(products).findLowStock();
    }
}

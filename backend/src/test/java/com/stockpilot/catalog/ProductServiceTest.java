package com.stockpilot.catalog;

import com.stockpilot.audit.AuditService;
import com.stockpilot.contact.SupplierRepository;
import com.stockpilot.notification.NotificationService;
import com.stockpilot.user.UserRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {
    @Mock ProductRepository products;
    @Mock CategoryRepository categories;
    @Mock SupplierRepository suppliers;
    @Mock UserRepository users;
    @Mock AuditService audit;
    @Mock NotificationService notifications;
    @InjectMocks ProductService service;

    private ProductService.ProductRequest request(String sku) {
        return new ProductService.ProductRequest(sku, "Product", null, 1L, null, "each",
                new BigDecimal("0.00"), new BigDecimal("5.00"), 2);
    }

    @Test
    void createRejectsDuplicateSkuBeforeSaving() {
        when(products.existsBySkuIgnoreCase("DUPLICATE")).thenReturn(true);
        assertThrows(IllegalStateException.class, () -> service.create(request("DUPLICATE"), "admin@example.test"));
        verify(products).existsBySkuIgnoreCase("DUPLICATE");
    }

    @Test
    void createEvaluatesStockAlertForNewProduct() {
        when(products.existsBySkuIgnoreCase("NEW-SKU")).thenReturn(false);
        when(categories.findById(1L)).thenReturn(Optional.of(new Category("Category", null)));
        when(products.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(users.findByEmailIgnoreCase("admin@example.test"))
                .thenReturn(Optional.of(new com.stockpilot.user.UserEntity(
                        "Admin", "admin@example.test", "hash", com.stockpilot.user.Role.ADMIN)));

        service.create(request("NEW-SKU"), "admin@example.test");

        verify(notifications).evaluate(any(Product.class));
    }

    @Test
    void updateRejectsSkuOwnedByAnotherProduct() {
        Product existing = new Product("OLD-SKU", "Product", null, new Category("Category", null), "each",
                BigDecimal.ONE, BigDecimal.TEN, 2);
        when(products.findByIdForUpdate(1L)).thenReturn(Optional.of(existing));
        when(products.existsBySkuIgnoreCase("OTHER-SKU")).thenReturn(true);
        assertThrows(IllegalStateException.class,
                () -> service.update(1L, request("OTHER-SKU"), "admin@example.test"));
        verify(products).existsBySkuIgnoreCase("OTHER-SKU");
    }

    @Test
    void csvImportCreatesNewProductsWithoutChangingInventoryState() {
        Category category = new Category("Category", null);
        when(users.findByEmailIgnoreCase("admin@example.test"))
                .thenReturn(Optional.of(new com.stockpilot.user.UserEntity(
                        "Admin", "admin@example.test", "hash", com.stockpilot.user.Role.ADMIN)));
        when(categories.findById(1L)).thenReturn(Optional.of(category));
        when(products.existsBySkuIgnoreCase("CSV-1")).thenReturn(false);
        when(products.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        String csv = "sku,name,description,categoryId,supplierId,unit,costPrice,sellingPrice,reorderThreshold,quantityOnHand,quantityReserved,active\r\n"
                + "CSV-1,Imported,,1,,each,1.00,2.50,3,900,20,false\r\n";

        ProductService.ImportResult result = service.importCsv(csv, "admin@example.test");

        org.mockito.ArgumentCaptor<Product> saved = org.mockito.ArgumentCaptor.forClass(Product.class);
        verify(products).save(saved.capture());
        assertEquals(1, result.imported());
        assertEquals(0, saved.getValue().getQuantityOnHand());
        assertEquals(0, saved.getValue().getQuantityReserved());
        assertEquals("CSV-1", saved.getValue().getSku());
        assertTrue(saved.getValue().isActive());
        verify(audit).record(any(), eq("PRODUCT_IMPORTED"), eq("Product"), any(), anyString());
    }
}

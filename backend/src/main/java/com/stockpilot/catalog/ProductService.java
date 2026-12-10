package com.stockpilot.catalog;

import com.stockpilot.audit.AuditService;
import com.stockpilot.contact.Supplier;
import com.stockpilot.contact.SupplierRepository;
import com.stockpilot.notification.NotificationService;
import com.stockpilot.user.UserEntity;
import com.stockpilot.user.UserRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProductService {
    private final ProductRepository products;
    private final CategoryRepository categories;
    private final SupplierRepository suppliers;
    private final UserRepository users;
    private final AuditService audit;
    private final NotificationService notifications;

    public ProductService(ProductRepository products, CategoryRepository categories, SupplierRepository suppliers,
                          UserRepository users, AuditService audit, NotificationService notifications) {
        this.products = products; this.categories = categories; this.suppliers = suppliers;
        this.users = users; this.audit = audit; this.notifications = notifications;
    }

    @Transactional
    public Page<ProductResponse> find(String search, Boolean active, Long categoryId, Long supplierId,
                                      String stockStatus, Pageable pageable, boolean includeCostPrice,
                                      boolean includeSupplier) {
        String status = stockStatus == null || stockStatus.isBlank() ? null : stockStatus.trim().toUpperCase(Locale.ROOT);
        if (status != null && !Set.of("LOW", "OUT", "IN_STOCK").contains(status)) {
            throw new IllegalArgumentException("Stock status must be LOW, OUT, or IN_STOCK.");
        }
        Pageable bounded = PageRequest.of(pageable.getPageNumber(), Math.min(pageable.getPageSize(), 100), pageable.getSort());
        return products.search(search == null || search.isBlank() ? null : search.trim(), active,
                categoryId, supplierId, status, bounded)
                .map(product -> ProductResponse.from(product, includeCostPrice, includeSupplier));
    }

    @Transactional
    public ProductResponse findById(Long id, boolean includeCostPrice, boolean includeSupplier, boolean includeInactive) {
        Product product = products.findDetailedById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
        if (!product.isActive() && !includeInactive) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found.");
        }
        return ProductResponse.from(product, includeCostPrice, includeSupplier);
    }

    @Transactional
    public ProductResponse create(ProductRequest request, String email) {
        validatePrices(request.costPrice(), request.sellingPrice());
        if (products.existsBySkuIgnoreCase(request.sku().trim())) throw new IllegalStateException("A product with this SKU already exists.");
        Category category = categories.findById(request.categoryId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found."));
        Supplier supplier = validateReferencesActive(category, request.supplierId());
        Product product = new Product(request.sku().trim(), request.name().trim(), request.description(),
                category, supplier, request.unit().trim(), request.costPrice(), request.sellingPrice(), request.reorderThreshold());
        Product saved = products.save(product);
        notifications.evaluate(saved);
        audit.record(actor(email), "PRODUCT_CREATED", "Product", saved.getId(), "Product catalogue record created.");
        return ProductResponse.from(saved, true, true);
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest request, String email) {
        validatePrices(request.costPrice(), request.sellingPrice());
        Product product = products.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
        if (!product.getSku().equalsIgnoreCase(request.sku().trim())
                && products.existsBySkuIgnoreCase(request.sku().trim())) {
            throw new IllegalStateException("A product with this SKU already exists.");
        }
        Category category = categories.findById(request.categoryId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found."));
        Supplier supplier = validateReferencesActive(category, request.supplierId());
        product.update(request.sku().trim(), request.name().trim(), request.description(), category, supplier, request.unit().trim(),
                request.costPrice(), request.sellingPrice(), request.reorderThreshold());
        notifications.evaluate(product);
        audit.record(actor(email), "PRODUCT_UPDATED", "Product", product.getId(), "Catalogue details updated; inventory quantity unchanged.");
        return ProductResponse.from(product, true, true);
    }

    @Transactional
    public void deactivate(Long id, String email) {
        Product product = products.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
        product.deactivate();
        notifications.evaluate(product);
        audit.record(actor(email), "PRODUCT_DEACTIVATED", "Product", product.getId(), "Product deactivated; historical references preserved.");
    }

    @Transactional(readOnly = true)
    public String exportCsv() {
        StringBuilder csv = new StringBuilder("sku,name,description,categoryId,supplierId,unit,costPrice,sellingPrice,reorderThreshold,quantityOnHand,quantityReserved,active\r\n");
        for (Product product : products.findAllForExport()) {
            appendCsvRow(csv, List.of(
                    product.getSku(), product.getName(), nullToEmpty(product.getDescription()),
                    String.valueOf(product.getCategory().getId()),
                    product.getSupplier() == null ? "" : String.valueOf(product.getSupplier().getId()),
                    product.getUnit(), product.getCostPrice().toPlainString(), product.getSellingPrice().toPlainString(),
                    String.valueOf(product.getReorderThreshold()), String.valueOf(product.getQuantityOnHand()),
                    String.valueOf(product.getQuantityReserved()), String.valueOf(product.isActive())));
        }
        return csv.toString();
    }

    @Transactional
    public ImportResult importCsv(String csv, String email) {
        if (csv == null || csv.isBlank()) throw new IllegalArgumentException("CSV content is required.");
        if (csv.length() > 5_000_000) throw new IllegalArgumentException("CSV file exceeds the 5 MB limit.");
        List<List<String>> rows = parseCsv(csv);
        List<String> expectedHeader = List.of("sku", "name", "description", "categoryid", "supplierid",
                "unit", "costprice", "sellingprice", "reorderthreshold", "quantityonhand", "quantityreserved", "active");
        if (rows.isEmpty() || rows.get(0).size() != expectedHeader.size()
                || !rows.get(0).stream().map(value -> value.trim().replace("\uFEFF", "").toLowerCase(Locale.ROOT))
                .toList().equals(expectedHeader)) {
            throw new IllegalArgumentException("CSV header must match the product export format.");
        }
        if (rows.size() > 2_001) throw new IllegalArgumentException("CSV import is limited to 2,000 products per request.");

        UserEntity importer = actor(email);
        int imported = 0;
        for (int index = 1; index < rows.size(); index++) {
            List<String> row = rows.get(index);
            if (row.size() == 1 && row.get(0).isBlank()) continue;
            try {
                if (row.size() != expectedHeader.size()) throw new IllegalArgumentException("Expected 12 columns.");
                String sku = requiredCsvValue(row, 0, "SKU");
                String name = requiredCsvValue(row, 1, "name");
                String description = emptyToNull(row.get(2));
                Long categoryId = Long.valueOf(requiredCsvValue(row, 3, "categoryId"));
                Long supplierId = emptyToNull(row.get(4)) == null ? null : Long.valueOf(row.get(4).trim());
                String unit = requiredCsvValue(row, 5, "unit");
                BigDecimal cost = new BigDecimal(requiredCsvValue(row, 6, "costPrice"));
                BigDecimal price = new BigDecimal(requiredCsvValue(row, 7, "sellingPrice"));
                int reorder = Integer.parseInt(requiredCsvValue(row, 8, "reorderThreshold"));
                if (sku.length() > 60 || name.length() > 160 || unit.length() > 30
                        || (description != null && description.length() > 1000) || reorder < 0) {
                    throw new IllegalArgumentException("A value exceeds its allowed length or range.");
                }
                validatePrices(cost, price);
                if (products.existsBySkuIgnoreCase(sku)) throw new IllegalArgumentException("SKU already exists: " + sku);
                Category category = categories.findById(categoryId).orElseThrow(() ->
                        new IllegalArgumentException("Category does not exist: " + categoryId));
                Supplier supplier = validateReferencesActive(category, supplierId);
                Product product = new Product(sku, name, description, category, supplier,
                        unit, cost, price, reorder);
                Product saved = products.save(product);
                notifications.evaluate(saved);
                audit.record(importer, "PRODUCT_IMPORTED", "Product", saved.getId(), "Product imported from CSV.");
                imported++;
            } catch (RuntimeException error) {
                throw new IllegalArgumentException("CSV row " + (index + 1) + ": " + error.getMessage(), error);
            }
        }
        return new ImportResult(imported);
    }

    private Supplier validateReferencesActive(Category category, Long supplierId) {
        if (!category.isActive()) throw new IllegalArgumentException("Products must use an active category.");
        Supplier supplier = findSupplier(supplierId);
        if (supplierId != null) {
            if (!supplier.isActive()) throw new IllegalArgumentException("Products must use an active supplier.");
        }
        return supplier;
    }

    private Supplier findSupplier(Long supplierId) {
        if (supplierId == null) return null;
        return suppliers.findById(supplierId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Supplier not found."));
    }

    private String requiredCsvValue(List<String> row, int index, String field) {
        String value = row.get(index).trim();
        if (value.isEmpty()) throw new IllegalArgumentException(field + " is required.");
        return value;
    }

    private String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private void appendCsvRow(StringBuilder csv, List<String> values) {
        for (int index = 0; index < values.size(); index++) {
            if (index > 0) csv.append(',');
            String value = values.get(index);
            if (value.contains(",") || value.contains("\"") || value.contains("\r") || value.contains("\n")) {
                csv.append('"').append(value.replace("\"", "\"\"")).append('"');
            } else {
                csv.append(value);
            }
        }
        csv.append("\r\n");
    }

    private List<List<String>> parseCsv(String source) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int index = 0; index < source.length(); index++) {
            char current = source.charAt(index);
            if (quoted) {
                if (current == '"' && index + 1 < source.length() && source.charAt(index + 1) == '"') {
                    field.append('"');
                    index++;
                } else if (current == '"') {
                    quoted = false;
                } else {
                    field.append(current);
                }
            } else if (current == '"' && field.length() == 0) {
                quoted = true;
            } else if (current == ',') {
                row.add(field.toString());
                field.setLength(0);
            } else if (current == '\n' || current == '\r') {
                if (current == '\r' && index + 1 < source.length() && source.charAt(index + 1) == '\n') index++;
                row.add(field.toString());
                field.setLength(0);
                rows.add(row);
                row = new ArrayList<>();
                if (rows.size() > 2_001) throw new IllegalArgumentException("CSV import is limited to 2,000 products per request.");
            } else {
                field.append(current);
            }
        }
        if (quoted) throw new IllegalArgumentException("CSV contains an unterminated quoted value.");
        if (field.length() > 0 || !row.isEmpty()) {
            row.add(field.toString());
            rows.add(row);
        }
        return rows;
    }

    private UserEntity actor(String email) {
        return users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.UNAUTHORIZED, "User session is no longer valid."));
    }

    private void validatePrices(BigDecimal costPrice, BigDecimal sellingPrice) {
        if (costPrice.signum() < 0 || sellingPrice.signum() <= 0) throw new IllegalArgumentException("Prices must be non-negative and selling price must be greater than zero.");
        if (costPrice.scale() > 2 || sellingPrice.scale() > 2
                || costPrice.precision() - costPrice.scale() > 10
                || sellingPrice.precision() - sellingPrice.scale() > 10) {
            throw new IllegalArgumentException("Prices must fit the supported 10-digit, 2-decimal currency format.");
        }
    }

    public record ProductRequest(
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 60) String sku,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 160) String name,
            @jakarta.validation.constraints.Size(max = 1000) String description,
            @jakarta.validation.constraints.NotNull Long categoryId,
            @jakarta.validation.constraints.Positive Long supplierId,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 30) String unit,
            @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.DecimalMin("0.00") BigDecimal costPrice,
            @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.DecimalMin(value = "0.01") BigDecimal sellingPrice,
            @jakarta.validation.constraints.Min(0) int reorderThreshold) {}

    public record ProductResponse(Long id, String sku, String name, String description, Long categoryId, String category,
                                  Long supplierId, String supplier,
                                  String unit, BigDecimal costPrice, BigDecimal sellingPrice,
                                  int reorderThreshold, int quantityOnHand, int quantityReserved,
                                  boolean active, java.time.Instant createdAt, java.time.Instant updatedAt) {
        static ProductResponse from(Product product, boolean includeCostPrice, boolean includeSupplier) {
            return new ProductResponse(product.getId(), product.getSku(), product.getName(), product.getDescription(),
                    product.getCategory().getId(), product.getCategory().getName(),
                    !includeSupplier || product.getSupplier() == null ? null : product.getSupplier().getId(),
                    !includeSupplier || product.getSupplier() == null ? null : product.getSupplier().getName(),
                    product.getUnit(), includeCostPrice ? product.getCostPrice() : null, product.getSellingPrice(),
                    product.getReorderThreshold(), product.getQuantityOnHand(), product.getQuantityReserved(),
                    product.isActive(), product.getCreatedAt(), product.getUpdatedAt());
        }
    }
    public record ImportResult(int imported) {}
}

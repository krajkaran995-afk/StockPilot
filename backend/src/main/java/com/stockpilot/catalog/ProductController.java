package com.stockpilot.catalog;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import com.stockpilot.security.RbacService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/products")
public class ProductController {
    private final ProductService service;
    private final RbacService rbac;
    public ProductController(ProductService service, RbacService rbac) { this.service = service; this.rbac = rbac; }

    @GetMapping
    @PreAuthorize("@rbac.canViewProductListing(authentication, #active)")
    Page<ProductService.ProductResponse> find(@RequestParam(required = false) String search,
                                               @RequestParam(required = false) Boolean active,
                                               @RequestParam(required = false) Long categoryId,
                                               @RequestParam(required = false) Long supplierId,
                                               @RequestParam(required = false) String stockStatus,
                                               Pageable pageable, Authentication authentication) {
        Boolean activeFilter = active == null && !rbac.canManageProducts(authentication) ? true : active;
        return service.find(search, activeFilter, categoryId, supplierId, stockStatus, pageable,
                rbac.canViewProductCosts(authentication), rbac.canViewSuppliers(authentication));
    }

    @GetMapping("/{id}")
    ProductService.ProductResponse findById(@PathVariable Long id, Authentication authentication) {
        return service.findById(id, rbac.canViewProductCosts(authentication), rbac.canViewSuppliers(authentication),
                rbac.canManageProducts(authentication));
    }

    @PostMapping
    @PreAuthorize("@rbac.canManageProducts(authentication)")
    ProductService.ProductResponse create(@Valid @RequestBody ProductService.ProductRequest request, Authentication auth) {
        return service.create(request, auth.getName());
    }

    @PutMapping("/{id}")
    @PreAuthorize("@rbac.canManageProducts(authentication)")
    ProductService.ProductResponse update(@PathVariable Long id, @Valid @RequestBody ProductService.ProductRequest request, Authentication auth) {
        return service.update(id, request, auth.getName());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@rbac.canManageProducts(authentication)")
    void deactivate(@PathVariable Long id, Authentication auth) { service.deactivate(id, auth.getName()); }

    @GetMapping(value = "/export", produces = "text/csv")
    @PreAuthorize("@rbac.canManageProducts(authentication)")
    ResponseEntity<String> exportCsv() {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"stockpilot-products.csv\"")
                .body(service.exportCsv());
    }

    @PostMapping(value = "/import", consumes = "text/csv", produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("@rbac.canManageProducts(authentication)")
    ProductService.ImportResult importCsv(@RequestBody String csv, Authentication auth) {
        return service.importCsv(csv, auth.getName());
    }
}

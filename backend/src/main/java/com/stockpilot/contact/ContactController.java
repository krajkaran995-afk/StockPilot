package com.stockpilot.contact;

import com.stockpilot.audit.AuditService;
import com.stockpilot.user.UserEntity;
import com.stockpilot.user.UserRepository;
import jakarta.validation.Valid;
import jakarta.transaction.Transactional;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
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
public class ContactController {
    private final SupplierRepository suppliers;
    private final CustomerRepository customers;
    private final UserRepository users;
    private final AuditService audit;

    public ContactController(SupplierRepository suppliers, CustomerRepository customers, UserRepository users, AuditService audit) {
        this.suppliers = suppliers;
        this.customers = customers;
        this.users = users;
        this.audit = audit;
    }

    @GetMapping("/api/v1/suppliers")
    @PreAuthorize("@rbac.canViewSuppliers(authentication)")
    Page<SupplierResponse> suppliers(@RequestParam(required = false) String search, @RequestParam(required = false) Boolean active, Pageable pageable) {
        return suppliers.searchSuppliers(search == null || search.isBlank() ? null : search.trim(), active, pageable).map(SupplierResponse::from);
    }

    @PostMapping("/api/v1/suppliers")
    @Transactional
    @PreAuthorize("@rbac.canManageSuppliers(authentication)")
    SupplierResponse createSupplier(@Valid @RequestBody SupplierRequest request, Authentication auth) {
        Supplier saved = suppliers.save(new Supplier(request.name().trim(), request.contactPerson(), request.email(), request.phone(), request.address(), request.notes()));
        audit.record(actor(auth), "SUPPLIER_CREATED", "Supplier", saved.getId(), "Supplier created.");
        return SupplierResponse.from(saved);
    }

    @GetMapping("/api/v1/suppliers/{id}")
    @PreAuthorize("@rbac.canViewSuppliers(authentication)")
    SupplierResponse findSupplier(@PathVariable Long id) {
        return SupplierResponse.from(suppliers.findById(id).orElseThrow(() ->
                new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Supplier not found.")));
    }

    @PutMapping("/api/v1/suppliers/{id}")
    @Transactional
    @PreAuthorize("@rbac.canManageSuppliers(authentication)")
    SupplierResponse updateSupplier(@PathVariable Long id, @Valid @RequestBody SupplierRequest request, Authentication auth) {
        Supplier supplier = suppliers.findById(id).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND, "Supplier not found."));
        supplier.update(request.name().trim(), request.contactPerson(), request.email(), request.phone(), request.address(), request.notes());
        audit.record(actor(auth), "SUPPLIER_UPDATED", "Supplier", id, "Supplier details updated.");
        return SupplierResponse.from(supplier);
    }

    @DeleteMapping("/api/v1/suppliers/{id}")
    @Transactional
    @PreAuthorize("@rbac.canManageSuppliers(authentication)")
    void deactivateSupplier(@PathVariable Long id, Authentication auth) {
        suppliers.findById(id).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND, "Supplier not found.")).deactivate();
        audit.record(actor(auth), "SUPPLIER_DEACTIVATED", "Supplier", id, "Supplier deactivated.");
    }

    private UserEntity actor(Authentication authentication) {
        return users.findByEmailIgnoreCase(authentication.getName()).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.UNAUTHORIZED, "User session is no longer valid."));
    }

    @GetMapping("/api/v1/customers")
    @PreAuthorize("@rbac.canViewCustomers(authentication)")
    Page<CustomerResponse> customers(@RequestParam(required = false) String search,
                                     @RequestParam(required = false) Boolean active, Pageable pageable) {
        return customers.search(search == null || search.isBlank() ? null : search.trim(), active, pageable)
                .map(CustomerResponse::from);
    }

    @PostMapping("/api/v1/customers")
    @Transactional
    @PreAuthorize("@rbac.canManageCustomers(authentication)")
    CustomerResponse createCustomer(@Valid @RequestBody CustomerRequest request, Authentication auth) {
        Customer saved = customers.save(new Customer(request.name().trim(), request.email(), request.phone(), request.billingAddress()));
        audit.record(actor(auth), "CUSTOMER_CREATED", "Customer", saved.getId(), "Customer created.");
        return CustomerResponse.from(saved);
    }

    @GetMapping("/api/v1/customers/{id}")
    @PreAuthorize("@rbac.canViewCustomers(authentication)")
    CustomerResponse findCustomer(@PathVariable Long id) {
        return CustomerResponse.from(customers.findById(id).orElseThrow(() ->
                new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Customer not found.")));
    }

    @PutMapping("/api/v1/customers/{id}")
    @Transactional
    @PreAuthorize("@rbac.canManageCustomers(authentication)")
    CustomerResponse updateCustomer(@PathVariable Long id, @Valid @RequestBody CustomerRequest request, Authentication auth) {
        Customer customer = customers.findById(id).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND, "Customer not found."));
        customer.update(request.name().trim(), request.email(), request.phone(), request.billingAddress());
        audit.record(actor(auth), "CUSTOMER_UPDATED", "Customer", id, "Customer details updated.");
        return CustomerResponse.from(customer);
    }

    @DeleteMapping("/api/v1/customers/{id}")
    @Transactional
    @PreAuthorize("@rbac.canManageCustomers(authentication)")
    void deactivateCustomer(@PathVariable Long id, Authentication auth) {
        customers.findById(id).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND, "Customer not found.")).deactivate();
        audit.record(actor(auth), "CUSTOMER_DEACTIVATED", "Customer", id, "Customer deactivated.");
    }

    public record SupplierRequest(@NotBlank @Size(max = 160) String name, @Size(max = 140) String contactPerson,
                                  @Email @Size(max = 190) String email, @Size(max = 40) String phone,
                                  @Size(max = 500) String address, @Size(max = 1000) String notes) {}
    public record CustomerRequest(@NotBlank @Size(max = 160) String name, @Email @Size(max = 190) String email,
                                  @Size(max = 40) String phone, @Size(max = 500) String billingAddress) {}
    public record SupplierResponse(Long id, String name, String contactPerson, String email, String phone, String address, String notes, boolean active) {
        static SupplierResponse from(Supplier supplier) { return new SupplierResponse(supplier.getId(), supplier.getName(), supplier.getContactPerson(), supplier.getEmail(), supplier.getPhone(), supplier.getAddress(), supplier.getNotes(), supplier.isActive()); }
    }
    public record CustomerResponse(Long id, String name, String email, String phone, String billingAddress, boolean active) {
        static CustomerResponse from(Customer customer) { return new CustomerResponse(customer.getId(), customer.getName(), customer.getEmail(), customer.getPhone(), customer.getBillingAddress(), customer.isActive()); }
    }
}

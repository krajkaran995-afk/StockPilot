package com.stockpilot.contact;

import com.stockpilot.common.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "customers")
public class Customer extends AuditedEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 160)
    private String name;
    @Column(unique = true, length = 190)
    private String email;
    @Column(length = 40)
    private String phone;
    @Column(name = "billing_address", length = 500)
    private String billingAddress;
    @Column(nullable = false)
    private boolean active = true;
    protected Customer() {}
    public Customer(String name, String email, String phone, String billingAddress) {
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.billingAddress = billingAddress;
    }
    public Long getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getBillingAddress() { return billingAddress; }
    public boolean isActive() { return active; }
    public void update(String name, String email, String phone, String billingAddress) {
        this.name = name; this.email = email; this.phone = phone; this.billingAddress = billingAddress;
    }
    public void deactivate() { active = false; }
}

package com.stockpilot.contact;

import com.stockpilot.common.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "suppliers")
public class Supplier extends AuditedEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 160)
    private String name;
    @Column(name = "contact_person", length = 140)
    private String contactPerson;
    @Column(length = 190)
    private String email;
    @Column(length = 40)
    private String phone;
    @Column(length = 500)
    private String address;
    @Column(nullable = false)
    private boolean active = true;
    @Column(length = 1000)
    private String notes;
    protected Supplier() {}
    public Supplier(String name, String contactPerson, String email, String phone, String address, String notes) {
        this.name = name;
        this.contactPerson = contactPerson;
        this.email = email;
        this.phone = phone;
        this.address = address;
        this.notes = notes;
    }
    public Long getId() { return id; }
    public String getName() { return name; }
    public String getContactPerson() { return contactPerson; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getAddress() { return address; }
    public boolean isActive() { return active; }
    public String getNotes() { return notes; }
    public void update(String name, String contactPerson, String email, String phone, String address, String notes) {
        this.name = name; this.contactPerson = contactPerson; this.email = email;
        this.phone = phone; this.address = address; this.notes = notes;
    }
    public void deactivate() { active = false; }
}

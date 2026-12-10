package com.stockpilot.orders;

import com.stockpilot.user.UserEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "sales_order_status_history")
public class SalesOrderStatusHistory {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sales_order_id", nullable = false)
    private SalesOrder order;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_id", nullable = false)
    private UserEntity actor;
    @Column(name = "from_status", length = 24)
    private String fromStatus;
    @Column(name = "to_status", nullable = false, length = 24)
    private String toStatus;
    @Column(length = 500)
    private String notes;
    @Column(name = "changed_at", nullable = false)
    private Instant changedAt = Instant.now();

    protected SalesOrderStatusHistory() {}
    public SalesOrderStatusHistory(SalesOrder order, UserEntity actor, String fromStatus, String toStatus, String notes) {
        this.order = order;
        this.actor = actor;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.notes = notes;
    }
    public Long getId() { return id; }
    public String getFromStatus() { return fromStatus; }
    public String getToStatus() { return toStatus; }
    public String getNotes() { return notes; }
    public Instant getChangedAt() { return changedAt; }
    public String getActorName() { return actor.getName(); }
}

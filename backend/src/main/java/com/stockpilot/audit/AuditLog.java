package com.stockpilot.audit;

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
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "audit_logs")
public class AuditLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_id", nullable = false)
    private UserEntity actor;
    @Column(nullable = false, length = 80)
    private String action;
    @Column(name = "entity_type", nullable = false, length = 80)
    private String entityType;
    @Column(name = "entity_id", nullable = false, length = 80)
    private String entityId;
    @Column(name = "request_id", length = 80)
    private String requestId;
    @Column(length = 1000)
    private String summary;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    protected AuditLog() {}
    public AuditLog(UserEntity actor, String action, String entityType, String entityId, String requestId, String summary) {
        this.actor = actor; this.action = action; this.entityType = entityType; this.entityId = entityId;
        this.requestId = requestId; this.summary = summary; this.createdAt = Instant.now();
    }
    public Long getId() { return id; }
    public UserEntity getActor() { return actor; }
    public String getAction() { return action; }
    public String getEntityType() { return entityType; }
    public String getEntityId() { return entityId; }
    public String getRequestId() { return requestId; }
    public String getSummary() { return summary; }
    public Instant getCreatedAt() { return createdAt; }
}

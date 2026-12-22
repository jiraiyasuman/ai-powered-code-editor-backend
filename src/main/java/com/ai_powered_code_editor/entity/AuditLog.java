package com.ai_powered_code_editor.entity;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "audit_logs",
    indexes = {
        @Index(name = "idx_audit_user_created", columnList = "user_id,created_at")
    })
public class AuditLog extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "user_id", nullable = true, updatable = false)
    private User user;

    @Column(name = "action", nullable = false, length = 100, updatable = false)
    private String action;

    @Column(name = "entity_type", nullable = false, length = 50, updatable = false)
    private String entityType;

    @Column(name = "entity_id", updatable = false)
    private UUID entityId;

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        if (getId() != null) throw new IllegalStateException("Persisted user is immutable");
        this.user = user;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        if (getId() != null) throw new IllegalStateException("Persisted action is immutable");
        this.action = action;
    }

    public String getEntityType() {
        return entityType;
    }

    public void setEntityType(String entityType) {
        if (getId() != null) throw new IllegalStateException("Persisted entityType is immutable");
        this.entityType = entityType;
    }

    public UUID getEntityId() {
        return entityId;
    }

    public void setEntityId(UUID entityId) {
        if (getId() != null) throw new IllegalStateException("Persisted entityId is immutable");
        this.entityId = entityId;
    }

}
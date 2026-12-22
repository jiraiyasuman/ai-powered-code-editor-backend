package com.ai_powered_code_editor.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "refresh_tokens",
    indexes = {
        @Index(name = "idx_refresh_family", columnList = "family_id"),
        @Index(name = "idx_refresh_user", columnList = "user_id")
    })
public class RefreshToken extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private User user;

    @Column(name = "token_hash", nullable = false, length = 255, unique = true, updatable = false)
    private String tokenHash;

    @Column(name = "family_id", nullable = false, updatable = false)
    private UUID familyId;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        if (getId() != null) throw new IllegalStateException("Persisted user is immutable");
        this.user = user;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public void setTokenHash(String tokenHash) {
        if (getId() != null) throw new IllegalStateException("Persisted tokenHash is immutable");
        this.tokenHash = tokenHash;
    }

    public UUID getFamilyId() {
        return familyId;
    }

    public void setFamilyId(UUID familyId) {
        if (getId() != null) throw new IllegalStateException("Persisted familyId is immutable");
        this.familyId = familyId;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        if (getId() != null) throw new IllegalStateException("Persisted expiresAt is immutable");
        this.expiresAt = expiresAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public void setRevokedAt(Instant revokedAt) {
        this.revokedAt = revokedAt;
    }

	public RefreshToken(Instant createdAt, Instant updatedAt, String createdBy, String updatedBy, User user,
			String tokenHash, UUID familyId, Instant expiresAt, Instant revokedAt) {
		super(createdAt, updatedAt, createdBy, updatedBy);
		this.user = user;
		this.tokenHash = tokenHash;
		this.familyId = familyId;
		this.expiresAt = expiresAt;
		this.revokedAt = revokedAt;
	}

	public RefreshToken() {
		super();
		// TODO Auto-generated constructor stub
	}

	public RefreshToken(Instant createdAt, Instant updatedAt, String createdBy, String updatedBy) {
		super(createdAt, updatedAt, createdBy, updatedBy);
		// TODO Auto-generated constructor stub
	}

	@Override
	public String toString() {
        return "RefreshToken[redacted]";
	}
    
}

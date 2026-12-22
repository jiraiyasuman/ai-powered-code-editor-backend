package com.ai_powered_code_editor.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.*;

@Entity
@Table(name = "password_reset_tokens",
    indexes = {
        @Index(name = "idx_reset_user", columnList = "user_id")
    })
public class PasswordResetToken extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private User user;

    @Column(name = "token_hash", nullable = false, length = 255, unique = true, updatable = false)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(name = "used_at")
    private Instant usedAt;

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

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        if (getId() != null) throw new IllegalStateException("Persisted expiresAt is immutable");
        this.expiresAt = expiresAt;
    }

    public Instant getUsedAt() {
        return usedAt;
    }

    public void setUsedAt(Instant usedAt) {
        this.usedAt = usedAt;
    }

	public PasswordResetToken(Instant createdAt, Instant updatedAt, String createdBy, String updatedBy, User user,
			String tokenHash, Instant expiresAt, Instant usedAt) {
		super(createdAt, updatedAt, createdBy, updatedBy);
		this.user = user;
		this.tokenHash = tokenHash;
		this.expiresAt = expiresAt;
		this.usedAt = usedAt;
	}

	public PasswordResetToken() {
		super();
		// TODO Auto-generated constructor stub
	}

	public PasswordResetToken(Instant createdAt, Instant updatedAt, String createdBy, String updatedBy) {
		super(createdAt, updatedAt, createdBy, updatedBy);
		// TODO Auto-generated constructor stub
	}

	@Override
	public String toString() {
        return "PasswordResetToken[redacted]";
	}

	    
}

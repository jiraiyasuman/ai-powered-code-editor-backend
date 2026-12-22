package com.ai_powered_code_editor.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.ai_powered_code_editor.enums.ReviewStatus;

import jakarta.persistence.*;

@Entity
@Table(name = "reviews",
    uniqueConstraints = {
        @UniqueConstraint(name = "uq_reviews_project_idempotency", columnNames = {"project_id", "idempotency_key"})
    },
    indexes = {
        @Index(name = "idx_reviews_project_created", columnList = "project_id,created_at"),
        @Index(name = "idx_reviews_status", columnList = "status")
    })
public class Review extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false, updatable = false)
    private Project project;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ReviewStatus status = ReviewStatus.QUEUED;

    @Column(name = "review_score", precision = 5, scale = 2)
    private BigDecimal reviewScore;

    @Column(name = "summary", columnDefinition = "text")
    private String summary;

    @Column(name = "error_message", columnDefinition = "text")
    private String errorMessage;

    @Column(name = "score_version", length = 20)
    private String scoreVersion;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "coverage", columnDefinition = "jsonb")
    private Map<String, Object> coverage;

    @Column(name = "idempotency_key", nullable = false, length = 100, updatable = false)
    private String idempotencyKey;

    @Column(name = "completed_at")
    private Instant completedAt;

    public Project getProject() {
        return project;
    }

    public void setProject(Project project) {
        if (getId() != null) throw new IllegalStateException("Persisted project is immutable");
        this.project = project;
    }

    public ReviewStatus getStatus() {
        return status;
    }

    public void setStatus(ReviewStatus status) {
        this.status = status;
    }

    public BigDecimal getReviewScore() {
        return reviewScore;
    }

    public void setReviewScore(BigDecimal reviewScore) {
        this.reviewScore = reviewScore;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public String getScoreVersion() {
        return scoreVersion;
    }

    public void setScoreVersion(String scoreVersion) {
        this.scoreVersion = scoreVersion;
    }

    public Map<String, Object> getCoverage() {
        return coverage;
    }

    public void setCoverage(Map<String, Object> coverage) {
        this.coverage = coverage;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        if (getId() != null) throw new IllegalStateException("Persisted idempotencyKey is immutable");
        this.idempotencyKey = idempotencyKey;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

}

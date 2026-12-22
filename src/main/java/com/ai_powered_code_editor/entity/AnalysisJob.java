package com.ai_powered_code_editor.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import java.util.Map;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.ai_powered_code_editor.enums.JobStatus;
import com.ai_powered_code_editor.enums.JobType;

@Entity
@Table(name = "analysis_jobs",
    indexes = {
        @Index(name = "idx_jobs_status_available", columnList = "status,available_at"),
        @Index(name = "idx_jobs_review", columnList = "review_id")
    })
public class AnalysisJob extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "review_id", nullable = false, updatable = false)
    private Review review;

    @Enumerated(EnumType.STRING)
    @Column(name = "job_type", nullable = false, length = 20, updatable = false)
    private JobType jobType = JobType.REVIEW;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload", columnDefinition = "jsonb")
    private Map<String, Object> payload;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private JobStatus status = JobStatus.QUEUED;

    @Column(name = "attempts", nullable = false)
    private int attempts = 0;

    @Column(name = "available_at", nullable = false)
    private Instant availableAt = Instant.now();

    @Column(name = "lease_until")
    private Instant leaseUntil;

    @Column(name = "claim_token")
    private UUID claimToken;

    @Column(name = "error_message", columnDefinition = "text")
    private String errorMessage;

    public Review getReview() {
        return review;
    }

    public void setReview(Review review) {
        if (getId() != null) throw new IllegalStateException("Persisted review is immutable");
        this.review = review;
    }

    public JobType getJobType() {
        return jobType;
    }

    public void setJobType(JobType jobType) {
        if (getId() != null) throw new IllegalStateException("Persisted jobType is immutable");
        this.jobType = jobType;
    }

    public Map<String, Object> getPayload() {
        return payload;
    }

    public void setPayload(Map<String, Object> payload) {
        this.payload = payload;
    }

    public JobStatus getStatus() {
        return status;
    }

    public void setStatus(JobStatus status) {
        this.status = status;
    }

    public int getAttempts() {
        return attempts;
    }

    public void setAttempts(int attempts) {
        this.attempts = attempts;
    }

    public Instant getAvailableAt() {
        return availableAt;
    }

    public void setAvailableAt(Instant availableAt) {
        this.availableAt = availableAt;
    }

    public Instant getLeaseUntil() {
        return leaseUntil;
    }

    public void setLeaseUntil(Instant leaseUntil) {
        this.leaseUntil = leaseUntil;
    }

    public UUID getClaimToken() {
        return claimToken;
    }

    public void setClaimToken(UUID claimToken) {
        this.claimToken = claimToken;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

}


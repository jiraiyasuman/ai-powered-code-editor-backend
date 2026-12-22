package com.ai_powered_code_editor.entity;

import com.ai_powered_code_editor.enums.ExportStatus;
import com.ai_powered_code_editor.enums.ReportFormat;

import jakarta.persistence.*;

@Entity
@Table(name = "report_exports",
    indexes = {
        @Index(name = "idx_exports_review", columnList = "review_id")
    })
public class ReportExport extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "review_id", nullable = false, updatable = false)
    private Review review;

    @Enumerated(EnumType.STRING)
    @Column(name = "format", nullable = false, length = 20, updatable = false)
    private ReportFormat format;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ExportStatus status = ExportStatus.QUEUED;

    @Column(name = "storage_key", columnDefinition = "text", unique = true)
    private String storageKey;

    public Review getReview() {
        return review;
    }

    public void setReview(Review review) {
        if (getId() != null) throw new IllegalStateException("Persisted review is immutable");
        this.review = review;
    }

    public ReportFormat getFormat() {
        return format;
    }

    public void setFormat(ReportFormat format) {
        if (getId() != null) throw new IllegalStateException("Persisted format is immutable");
        this.format = format;
    }

    public ExportStatus getStatus() {
        return status;
    }

    public void setStatus(ExportStatus status) {
        this.status = status;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public void setStorageKey(String storageKey) {
        this.storageKey = storageKey;
    }

}

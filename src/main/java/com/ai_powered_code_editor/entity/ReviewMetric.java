package com.ai_powered_code_editor.entity;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.*;

@Entity
@Table(name = "review_metrics",
    indexes = {
        @Index(name = "idx_metrics_review", columnList = "review_id")
    })
public class ReviewMetric extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "review_id", nullable = false, updatable = false)
    private Review review;

    @Column(name = "source_file_id", updatable = false)
    private UUID sourceFileId;

    @Column(name = "total_lines")
    private Integer totalLines;

    @Column(name = "class_count")
    private Integer classCount;

    @Column(name = "function_count")
    private Integer functionCount;

    @Column(name = "cyclomatic_complexity")
    private Integer cyclomaticComplexity;

    @Column(name = "maintainability_index", precision = 5, scale = 2)
    private BigDecimal maintainabilityIndex;

    @Column(name = "avg_function_length", precision = 10, scale = 2)
    private BigDecimal avgFunctionLength;

    @Column(name = "algorithm_version", nullable = false, length = 30)
    private String algorithmVersion;

    public Review getReview() {
        return review;
    }

    public void setReview(Review review) {
        if (getId() != null) throw new IllegalStateException("Persisted review is immutable");
        this.review = review;
    }

    public UUID getSourceFileId() {
        return sourceFileId;
    }

    public void setSourceFileId(UUID sourceFileId) {
        if (getId() != null) throw new IllegalStateException("Persisted sourceFileId is immutable");
        this.sourceFileId = sourceFileId;
    }

    public Integer getTotalLines() {
        return totalLines;
    }

    public void setTotalLines(Integer totalLines) {
        this.totalLines = totalLines;
    }

    public Integer getClassCount() {
        return classCount;
    }

    public void setClassCount(Integer classCount) {
        this.classCount = classCount;
    }

    public Integer getFunctionCount() {
        return functionCount;
    }

    public void setFunctionCount(Integer functionCount) {
        this.functionCount = functionCount;
    }

    public Integer getCyclomaticComplexity() {
        return cyclomaticComplexity;
    }

    public void setCyclomaticComplexity(Integer cyclomaticComplexity) {
        this.cyclomaticComplexity = cyclomaticComplexity;
    }

    public BigDecimal getMaintainabilityIndex() {
        return maintainabilityIndex;
    }

    public void setMaintainabilityIndex(BigDecimal maintainabilityIndex) {
        this.maintainabilityIndex = maintainabilityIndex;
    }

    public BigDecimal getAvgFunctionLength() {
        return avgFunctionLength;
    }

    public void setAvgFunctionLength(BigDecimal avgFunctionLength) {
        this.avgFunctionLength = avgFunctionLength;
    }

    public String getAlgorithmVersion() {
        return algorithmVersion;
    }

    public void setAlgorithmVersion(String algorithmVersion) {
        this.algorithmVersion = algorithmVersion;
    }

    // Null sourceFileId denotes aggregate metrics for this review.
    // Flyway must define FK (review_id, source_file_id) -> review_files.
    public boolean isAggregate() {
        return sourceFileId == null;
    }

}

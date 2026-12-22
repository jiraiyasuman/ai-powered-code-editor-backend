package com.ai_powered_code_editor.entity;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.ai_powered_code_editor.enums.FindingCategory;
import com.ai_powered_code_editor.enums.FindingSource;
import com.ai_powered_code_editor.enums.Severity;

import jakarta.persistence.*;

@Entity
@Table(name = "review_findings",
    uniqueConstraints = {
        @UniqueConstraint(name = "uq_findings_review_fingerprint", columnNames = {"review_id", "fingerprint"})
    },
    indexes = {
        @Index(name = "idx_findings_review_severity", columnList = "review_id,severity")
    })
public class ReviewFinding extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumns({
        @JoinColumn(name = "review_id", referencedColumnName = "review_id", nullable = false, updatable = false),
        @JoinColumn(name = "source_file_id", referencedColumnName = "source_file_id", nullable = false, updatable = false)
    })
    private ReviewFile reviewFile;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 20)
    private FindingSource source;

    @Column(name = "tool_name", nullable = false, length = 80)
    private String toolName;

    @Column(name = "tool_version", length = 50)
    private String toolVersion;

    @Column(name = "rule_id", length = 100)
    private String ruleId;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 50)
    private FindingCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 20)
    private Severity severity;

    @Column(name = "issue", nullable = false, columnDefinition = "text")
    private String issue;

    @Column(name = "explanation", nullable = false, columnDefinition = "text")
    private String explanation;

    @Column(name = "suggestion", nullable = false, columnDefinition = "text")
    private String suggestion;

    @Column(name = "line_number")
    private Integer lineNumber;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "fingerprint", nullable = false, length = 64, columnDefinition = "char(64)", updatable = false)
    private String fingerprint;

    public ReviewFile getReviewFile() {
        return reviewFile;
    }

    public void setReviewFile(ReviewFile reviewFile) {
        if (getId() != null) throw new IllegalStateException("Persisted reviewFile is immutable");
        this.reviewFile = reviewFile;
    }

    public FindingSource getSource() {
        return source;
    }

    public void setSource(FindingSource source) {
        this.source = source;
    }

    public String getToolName() {
        return toolName;
    }

    public void setToolName(String toolName) {
        this.toolName = toolName;
    }

    public String getToolVersion() {
        return toolVersion;
    }

    public void setToolVersion(String toolVersion) {
        this.toolVersion = toolVersion;
    }

    public String getRuleId() {
        return ruleId;
    }

    public void setRuleId(String ruleId) {
        this.ruleId = ruleId;
    }

    public FindingCategory getCategory() {
        return category;
    }

    public void setCategory(FindingCategory category) {
        this.category = category;
    }

    public Severity getSeverity() {
        return severity;
    }

    public void setSeverity(Severity severity) {
        this.severity = severity;
    }

    public String getIssue() {
        return issue;
    }

    public void setIssue(String issue) {
        this.issue = issue;
    }

    public String getExplanation() {
        return explanation;
    }

    public void setExplanation(String explanation) {
        this.explanation = explanation;
    }

    public String getSuggestion() {
        return suggestion;
    }

    public void setSuggestion(String suggestion) {
        this.suggestion = suggestion;
    }

    public Integer getLineNumber() {
        return lineNumber;
    }

    public void setLineNumber(Integer lineNumber) {
        this.lineNumber = lineNumber;
    }

    public String getFingerprint() {
        return fingerprint;
    }

    public void setFingerprint(String fingerprint) {
        if (getId() != null) throw new IllegalStateException("Persisted fingerprint is immutable");
        this.fingerprint = fingerprint;
    }

}

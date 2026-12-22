package com.ai_powered_code_editor.entity;

import com.ai_powered_code_editor.enums.DocumentationType;

import jakarta.persistence.*;

@Entity
@Table(name = "documentation",
    indexes = {
        @Index(name = "idx_documentation_review", columnList = "review_id")
    })
public class Documentation extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "review_id", nullable = false, updatable = false)
    private Review review;

    @Enumerated(EnumType.STRING)
    @Column(name = "doc_type", nullable = false, length = 30)
    private DocumentationType docType;

    @Column(name = "content", nullable = false, columnDefinition = "text")
    private String content;

    public Review getReview() {
        return review;
    }

    public void setReview(Review review) {
        if (getId() != null) throw new IllegalStateException("Persisted review is immutable");
        this.review = review;
    }

    public DocumentationType getDocType() {
        return docType;
    }

    public void setDocType(DocumentationType docType) {
        this.docType = docType;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

}


package com.ai_powered_code_editor.key;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class ReviewFileId implements Serializable {

    private static final long serialVersionUID = 1L;

    @Column(name = "review_id", nullable = false)
    private UUID reviewId;

    @Column(name = "source_file_id", nullable = false)
    private UUID sourceFileId;

    protected ReviewFileId() {
    }

    public ReviewFileId(UUID reviewId, UUID sourceFileId) {
        this.reviewId = Objects.requireNonNull(reviewId);
        this.sourceFileId = Objects.requireNonNull(sourceFileId);
    }

    public UUID getReviewId() {
        return reviewId;
    }

    public UUID getSourceFileId() {
        return sourceFileId;
    }

    @Override
    public boolean equals(Object obj) {

        if (this == obj) {
            return true;
        }

        if (!(obj instanceof ReviewFileId other)) {
            return false;
        }

        return Objects.equals(reviewId, other.reviewId)
                && Objects.equals(sourceFileId, other.sourceFileId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(reviewId, sourceFileId);
    }

    @Override
    public String toString() {
        return "ReviewFileId [reviewId=" + reviewId
                + ", sourceFileId=" + sourceFileId + "]";
    }
}
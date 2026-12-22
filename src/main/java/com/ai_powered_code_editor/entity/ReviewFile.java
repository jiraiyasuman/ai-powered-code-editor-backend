package com.ai_powered_code_editor.entity;

import java.util.Objects;
import java.util.UUID;

import com.ai_powered_code_editor.key.ReviewFileId;

import jakarta.persistence.*;

@Entity
@Table(
    name = "review_files",
    indexes = {
        @Index(
            name = "idx_review_files_source",
            columnList = "source_file_id"
        )
    }
)
public class ReviewFile{

    @EmbeddedId
    private ReviewFileId id;

    @MapsId("reviewId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "review_id",
        nullable = false,
        updatable = false
    )
    private Review review;

    @MapsId("sourceFileId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "source_file_id",
        nullable = false,
        updatable = false
    )
    private SourceFile sourceFile;

    protected ReviewFile() {
    }

    public ReviewFile(Review review, SourceFile sourceFile) {

        this.review = Objects.requireNonNull(
                review, "Review cannot be null");

        this.sourceFile = Objects.requireNonNull(
                sourceFile, "Source file cannot be null");

        UUID reviewId = Objects.requireNonNull(
                review.getId(), "Review must have an assigned ID");

        UUID sourceFileId = Objects.requireNonNull(
                sourceFile.getId(), "Source file must have an assigned ID");

        if (review.getProject() == null
                || sourceFile.getProject() == null
                || review.getProject().getId() == null
                || !Objects.equals(
                    review.getProject().getId(),
                    sourceFile.getProject().getId())) {

            throw new IllegalArgumentException(
                "Review and source file must belong to the same project"
            );
        }

        this.id = new ReviewFileId(reviewId, sourceFileId);
    }

    public ReviewFileId getId() {
        return id;
    }

    public Review getReview() {
        return review;
    }

    public SourceFile getSourceFile() {
        return sourceFile;
    }

    @Override
    public String toString() {
        return "ReviewFile [id=" + id + "]";
    }
    
}
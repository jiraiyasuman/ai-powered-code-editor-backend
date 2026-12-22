package com.ai_powered_code_editor.repository;

import com.ai_powered_code_editor.entity.ReviewFile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Optional;
import com.ai_powered_code_editor.key.ReviewFileId;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface ReviewFileRepository extends JpaRepository<ReviewFile, ReviewFileId> {
    @EntityGraph(attributePaths = "sourceFile")
    Page<ReviewFile> findByReview_IdAndReview_Project_User_Id(
            UUID reviewId, UUID userId, Pageable pageable);

    Optional<ReviewFile> findByIdAndReview_Project_User_Id(
            ReviewFileId id, UUID userId);

    boolean existsByReview_IdAndSourceFile_IdAndReview_Project_User_Id(
            UUID reviewId, UUID sourceFileId, UUID userId);

    boolean existsBySourceFile_IdAndSourceFile_Project_User_Id(
            UUID sourceFileId, UUID userId);

    long countByReview_IdAndReview_Project_User_Id(UUID reviewId, UUID userId);
}

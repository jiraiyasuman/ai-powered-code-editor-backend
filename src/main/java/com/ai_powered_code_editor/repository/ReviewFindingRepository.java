package com.ai_powered_code_editor.repository;

import com.ai_powered_code_editor.entity.ReviewFinding;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Optional;
import com.ai_powered_code_editor.enums.FindingCategory;
import com.ai_powered_code_editor.enums.FindingSource;
import com.ai_powered_code_editor.enums.Severity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import java.util.UUID;

public interface ReviewFindingRepository extends JpaRepository<ReviewFinding, UUID>, JpaSpecificationExecutor<ReviewFinding> {
    Optional<ReviewFinding> findByIdAndReviewFile_Review_Project_User_Id(
            UUID findingId, UUID userId);

    Page<ReviewFinding> findByReviewFile_Review_IdAndReviewFile_Review_Project_User_Id(
            UUID reviewId, UUID userId, Pageable pageable);

    Page<ReviewFinding> findByReviewFile_Review_IdAndReviewFile_SourceFile_IdAndReviewFile_Review_Project_User_Id(
            UUID reviewId, UUID sourceFileId, UUID userId, Pageable pageable);

    Page<ReviewFinding> findByReviewFile_Review_IdAndReviewFile_Review_Project_User_IdAndSeverity(
            UUID reviewId, UUID userId, Severity severity, Pageable pageable);

    Page<ReviewFinding> findByReviewFile_Review_IdAndReviewFile_Review_Project_User_IdAndCategory(
            UUID reviewId, UUID userId, FindingCategory category, Pageable pageable);

    Page<ReviewFinding> findByReviewFile_Review_IdAndReviewFile_Review_Project_User_IdAndSource(
            UUID reviewId, UUID userId, FindingSource source, Pageable pageable);

    long countByReviewFile_Review_IdAndReviewFile_Review_Project_User_IdAndSeverity(
            UUID reviewId, UUID userId, Severity severity);

    // Internal analyzer deduplication; DB unique constraint remains authoritative.
    boolean existsByReviewFile_Review_IdAndFingerprint(UUID reviewId, String fingerprint);
}

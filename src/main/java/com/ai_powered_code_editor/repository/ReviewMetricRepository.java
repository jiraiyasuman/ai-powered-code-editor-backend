package com.ai_powered_code_editor.repository;

import com.ai_powered_code_editor.entity.ReviewMetric;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface ReviewMetricRepository extends JpaRepository<ReviewMetric, UUID> {
    Optional<ReviewMetric> findByIdAndReview_Project_User_Id(
            UUID metricId, UUID userId);

    Optional<ReviewMetric> findByReview_IdAndReview_Project_User_IdAndSourceFileIdIsNull(
            UUID reviewId, UUID userId);

    Optional<ReviewMetric> findByReview_IdAndReview_Project_User_IdAndSourceFileId(
            UUID reviewId, UUID userId, UUID sourceFileId);

    Page<ReviewMetric> findByReview_IdAndReview_Project_User_IdAndSourceFileIdIsNotNull(
            UUID reviewId, UUID userId, Pageable pageable);
}

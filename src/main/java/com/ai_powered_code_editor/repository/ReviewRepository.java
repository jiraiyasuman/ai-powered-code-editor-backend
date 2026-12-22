package com.ai_powered_code_editor.repository;

import com.ai_powered_code_editor.entity.Review;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Optional;
import java.util.Collection;
import com.ai_powered_code_editor.enums.ReviewStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import java.util.UUID;

public interface ReviewRepository extends JpaRepository<Review, UUID>, JpaSpecificationExecutor<Review> {
    Optional<Review> findByIdAndProject_User_Id(UUID reviewId, UUID userId);

    Optional<Review> findByIdAndProject_IdAndProject_User_Id(
            UUID reviewId, UUID projectId, UUID userId);

    Page<Review> findByProject_IdAndProject_User_Id(
            UUID projectId, UUID userId, Pageable pageable);

    Page<Review> findByProject_User_Id(UUID userId, Pageable pageable);

    Page<Review> findByProject_User_IdAndStatus(
            UUID userId, ReviewStatus status, Pageable pageable);

    Optional<Review> findByProject_IdAndProject_User_IdAndIdempotencyKey(
            UUID projectId, UUID userId, String idempotencyKey);

    boolean existsByProject_IdAndProject_User_IdAndStatusIn(
            UUID projectId, UUID userId, Collection<ReviewStatus> statuses);

    long countByProject_User_IdAndStatus(UUID userId, ReviewStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Review r where r.id = :id and r.project.user.id = :owner")
    Optional<Review> lockOwnedReview(@Param("id") UUID reviewId,
                                    @Param("owner") UUID userId);
}

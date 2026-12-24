package com.ai_powered_code_editor.repository;

import com.ai_powered_code_editor.entity.AnalysisJob;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Optional;
import java.time.Instant;
import java.util.List;
import java.util.Collection;
import com.ai_powered_code_editor.enums.JobStatus;
import com.ai_powered_code_editor.enums.JobType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface AnalysisJobRepository extends JpaRepository<AnalysisJob, UUID> {
    // Status endpoint: only expose a job from the authenticated customer's review.
    Optional<AnalysisJob> findByIdAndReview_Project_User_Id(UUID jobId, UUID userId);

    Page<AnalysisJob> findByReview_IdAndReview_Project_User_Id(
            UUID reviewId, UUID userId, Pageable pageable);

    boolean existsByReview_IdAndJobTypeAndStatusIn(
            UUID reviewId, JobType jobType, Collection<JobStatus> statuses);

    // Internal idempotency replay: lookup the original review job directly.
    Optional<AnalysisJob> findFirstByReview_IdAndJobTypeOrderByCreatedAtAsc(UUID reviewId, JobType jobType);

    // INTERNAL WORKER ONLY. PostgreSQL-specific.
    // Caller must claim each selected row and commit in the SAME short transaction.
    @Query(value = """
            SELECT j.* FROM analysis_jobs j
            WHERE (j.status = 'QUEUED' AND j.available_at <= :now)
               OR (j.status = 'RUNNING' AND j.lease_until <= :now)
            ORDER BY j.available_at, j.id
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<AnalysisJob> lockClaimableJobs(@Param("now") Instant now,
                                        @Param("batchSize") int batchSize);

    // Review consumers must never claim documentation/export jobs.
    @Query(value = """
            SELECT j.* FROM analysis_jobs j
            WHERE j.job_type = 'REVIEW' AND
                ((j.status = 'QUEUED' AND j.available_at <= :now)
                 OR (j.status = 'RUNNING' AND j.lease_until <= :now))
            ORDER BY j.available_at, j.id
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<AnalysisJob> lockClaimableReviewJobs(@Param("now") Instant now,
                                              @Param("batchSize") int batchSize);

    // Dedicated consumer for DOCUMENTATION and EXPORT; never claims REVIEW.
    @Query(value = """
            SELECT j.* FROM analysis_jobs j
            WHERE j.job_type IN ('DOCUMENTATION','EXPORT') AND
                ((j.status = 'QUEUED' AND j.available_at <= :now)
                 OR (j.status = 'RUNNING' AND j.lease_until <= :now))
            ORDER BY j.available_at, j.id
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<AnalysisJob> lockClaimableArtifactJobs(@Param("now") Instant now,
                                                @Param("batchSize") int batchSize);

    // INTERNAL WORKER ONLY. Fence stale workers using the claim token.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select j from AnalysisJob j
            where j.id = :jobId and j.claimToken = :claimToken
              and j.status = :status and j.leaseUntil > :now
            """)
    Optional<AnalysisJob> lockLiveClaim(@Param("jobId") UUID jobId,
                                       @Param("claimToken") UUID claimToken,
                                       @Param("status") JobStatus status,
                                       @Param("now") Instant now);
}

package com.ai_powered_code_editor.repository;

import com.ai_powered_code_editor.entity.ReportExport;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Optional;
import com.ai_powered_code_editor.enums.ReportFormat;
import com.ai_powered_code_editor.enums.ExportStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface ReportExportRepository extends JpaRepository<ReportExport, UUID> {
    Optional<ReportExport> findByIdAndReview_Project_User_Id(
            UUID exportId, UUID userId);

    Optional<ReportExport> findByIdAndReview_Project_User_IdAndStatus(
            UUID exportId, UUID userId, ExportStatus status);

    Page<ReportExport> findByReview_IdAndReview_Project_User_Id(
            UUID reviewId, UUID userId, Pageable pageable);

    Page<ReportExport> findByReview_IdAndReview_Project_User_IdAndFormat(
            UUID reviewId, UUID userId, ReportFormat format, Pageable pageable);
}

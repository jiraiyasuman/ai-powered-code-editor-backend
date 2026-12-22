package com.ai_powered_code_editor.repository;

import com.ai_powered_code_editor.entity.Documentation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Optional;
import com.ai_powered_code_editor.enums.DocumentationType;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface DocumentationRepository extends JpaRepository<Documentation, UUID> {
    Optional<Documentation> findByIdAndReview_Project_User_Id(
            UUID documentationId, UUID userId);

    Page<Documentation> findByReview_IdAndReview_Project_User_Id(
            UUID reviewId, UUID userId, Pageable pageable);

    Page<Documentation> findByReview_IdAndReview_Project_User_IdAndDocType(
            UUID reviewId, UUID userId, DocumentationType docType, Pageable pageable);
}

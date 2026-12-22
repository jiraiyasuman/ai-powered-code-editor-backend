package com.ai_powered_code_editor.repository;

import com.ai_powered_code_editor.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Optional;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {
    Page<AuditLog> findByUser_Id(UUID userId, Pageable pageable);

    Page<AuditLog> findByUser_IdAndAction(
            UUID userId, String action, Pageable pageable);

    Page<AuditLog> findByUser_IdAndCreatedAtBetween(
            UUID userId, Instant from, Instant to, Pageable pageable);

    long countByUser_IdAndActionAndCreatedAtAfter(
            UUID userId, String action, Instant since);
}

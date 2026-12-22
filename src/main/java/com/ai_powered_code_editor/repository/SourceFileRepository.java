package com.ai_powered_code_editor.repository;

import com.ai_powered_code_editor.entity.SourceFile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Optional;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface SourceFileRepository extends JpaRepository<SourceFile, UUID> {
    Optional<SourceFile> findByIdAndProject_IdAndProject_User_Id(
            UUID fileId, UUID projectId, UUID userId);

    Optional<SourceFile> findByIdAndProject_User_Id(UUID fileId, UUID userId);

    Page<SourceFile> findByProject_IdAndProject_User_Id(
            UUID projectId, UUID userId, Pageable pageable);

    // Validate every requested file ID belongs to the same owned project.
    List<SourceFile> findByIdInAndProject_IdAndProject_User_Id(
            Collection<UUID> fileIds, UUID projectId, UUID userId);

    boolean existsByProject_IdAndProject_User_IdAndFileHash(
            UUID projectId, UUID userId, String fileHash);

    long countByProject_IdAndProject_User_Id(UUID projectId, UUID userId);

    // Internal storage reconciliation only; not a public lookup.
    Optional<SourceFile> findByStorageKey(String storageKey);
}

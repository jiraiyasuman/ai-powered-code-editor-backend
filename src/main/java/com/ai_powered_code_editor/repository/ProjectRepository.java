package com.ai_powered_code_editor.repository;

import com.ai_powered_code_editor.entity.Project;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Optional;
import com.ai_powered_code_editor.enums.ProgrammingLanguage;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import java.util.UUID;

public interface ProjectRepository extends JpaRepository<Project, UUID>, JpaSpecificationExecutor<Project> {
    Optional<Project> findByIdAndUser_Id(UUID projectId, UUID userId);

    Page<Project> findByUser_Id(UUID userId, Pageable pageable);

    Page<Project> findByUser_IdAndProjectNameContainingIgnoreCase(
            UUID userId, String search, Pageable pageable);

    Page<Project> findByUser_IdAndLanguage(
            UUID userId, ProgrammingLanguage language, Pageable pageable);

    boolean existsByIdAndUser_Id(UUID projectId, UUID userId);

    long countByUser_Id(UUID userId);

    // For mutating project-scoped operations, acquire within a service transaction.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Project p where p.id = :id and p.user.id = :owner")
    Optional<Project> lockOwnedProject(@Param("id") UUID projectId,
                                      @Param("owner") UUID userId);
}

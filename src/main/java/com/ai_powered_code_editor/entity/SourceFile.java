package com.ai_powered_code_editor.entity;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.ai_powered_code_editor.enums.ProgrammingLanguage;

import jakarta.persistence.*;

@Entity
@Table(name = "source_files",
    indexes = {
        @Index(name = "idx_source_files_project_path", columnList = "project_id,relative_path")
    })
public class SourceFile extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false, updatable = false)
    private Project project;

    @Column(name = "file_name", nullable = false, length = 255, updatable = false)
    private String fileName;

    @Column(name = "relative_path", nullable = false, columnDefinition = "text", updatable = false)
    private String relativePath;

    @Column(name = "storage_key", nullable = false, columnDefinition = "text", unique = true, updatable = false)
    private String storageKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "language", nullable = false, length = 30, updatable = false)
    private ProgrammingLanguage language;

    @Column(name = "file_size", nullable = false, updatable = false)
    private long fileSize;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "file_hash", nullable = false, length = 64, columnDefinition = "char(64)", updatable = false)
    private String fileHash;

    public Project getProject() {
        return project;
    }

    public void setProject(Project project) {
        if (getId() != null) throw new IllegalStateException("Persisted project is immutable");
        this.project = project;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        if (getId() != null) throw new IllegalStateException("Persisted fileName is immutable");
        this.fileName = fileName;
    }

    public String getRelativePath() {
        return relativePath;
    }

    public void setRelativePath(String relativePath) {
        if (getId() != null) throw new IllegalStateException("Persisted relativePath is immutable");
        this.relativePath = relativePath;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public void setStorageKey(String storageKey) {
        if (getId() != null) throw new IllegalStateException("Persisted storageKey is immutable");
        this.storageKey = storageKey;
    }

    public ProgrammingLanguage getLanguage() {
        return language;
    }

    public void setLanguage(ProgrammingLanguage language) {
        if (getId() != null) throw new IllegalStateException("Persisted language is immutable");
        this.language = language;
    }

    public long getFileSize() {
        return fileSize;
    }

    public void setFileSize(long fileSize) {
        if (getId() != null) throw new IllegalStateException("Persisted fileSize is immutable");
        this.fileSize = fileSize;
    }

    public String getFileHash() {
        return fileHash;
    }

    public void setFileHash(String fileHash) {
        if (getId() != null) throw new IllegalStateException("Persisted fileHash is immutable");
        this.fileHash = fileHash;
    }

}

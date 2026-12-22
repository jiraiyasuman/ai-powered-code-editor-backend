package com.ai_powered_code_editor.entity;

import java.time.Instant;

import com.ai_powered_code_editor.enums.ProgrammingLanguage;
import com.ai_powered_code_editor.enums.UploadType;

import jakarta.persistence.*;

@Entity
@Table(name = "projects",
    indexes = {
        @Index(name = "idx_projects_user_created", columnList = "user_id,created_at")
    })
public class Project extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private User user;

    @Column(name = "project_name", nullable = false, length = 150)
    private String projectName;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "language", nullable = false, length = 30)
    private ProgrammingLanguage language;

    @Enumerated(EnumType.STRING)
    @Column(name = "upload_type", nullable = false, length = 30)
    private UploadType uploadType;

    @Column(name = "repository_url", columnDefinition = "text")
    private String repositoryUrl;

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        if (getId() != null) throw new IllegalStateException("Persisted user is immutable");
        this.user = user;
    }

    public String getProjectName() {
        return projectName;
    }

    public void setProjectName(String projectName) {
        this.projectName = projectName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public ProgrammingLanguage getLanguage() {
        return language;
    }

    public void setLanguage(ProgrammingLanguage language) {
        this.language = language;
    }

    public UploadType getUploadType() {
        return uploadType;
    }

    public void setUploadType(UploadType uploadType) {
        this.uploadType = uploadType;
    }

    public String getRepositoryUrl() {
        return repositoryUrl;
    }

    public void setRepositoryUrl(String repositoryUrl) {
        this.repositoryUrl = repositoryUrl;
    }

	public Project(Instant createdAt, Instant updatedAt, String createdBy, String updatedBy, User user,
			String projectName, String description, ProgrammingLanguage language, UploadType uploadType,
			String repositoryUrl) {
		super(createdAt, updatedAt, createdBy, updatedBy);
		this.user = user;
		this.projectName = projectName;
		this.description = description;
		this.language = language;
		this.uploadType = uploadType;
		this.repositoryUrl = repositoryUrl;
	}

	public Project() {
		super();
		// TODO Auto-generated constructor stub
	}

	public Project(Instant createdAt, Instant updatedAt, String createdBy, String updatedBy) {
		super(createdAt, updatedAt, createdBy, updatedBy);
		// TODO Auto-generated constructor stub
	}

	@Override
	public String toString() {
		return "Project [user=" + user + ", projectName=" + projectName + ", description=" + description + ", language="
				+ language + ", uploadType=" + uploadType + ", repositoryUrl=" + repositoryUrl + "]";
	}
    
}

package com.ai_powered_code_editor.service.impl;

import com.ai_powered_code_editor.dto.request.*;
import com.ai_powered_code_editor.dto.response.*;
import com.ai_powered_code_editor.dto.common.PageResponse;
import java.util.*;
import com.ai_powered_code_editor.cache.*;
import com.ai_powered_code_editor.entity.*;
import com.ai_powered_code_editor.enums.*;
import com.ai_powered_code_editor.repository.*;
import com.ai_powered_code_editor.service.*;
import com.ai_powered_code_editor.service.support.*;
import com.ai_powered_code_editor.util.Validation;
import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import java.time.*;
import static com.ai_powered_code_editor.service.support.ServiceSupport.*;

@Service
public class ProjectServiceImpl implements ProjectService {
    private final ProjectRepository projects;
    private final UserRepository users;
    private final SourceFileRepository files;
    private final ReviewRepository reviews;
    private final Validation validation;
    private final ServiceCache cache;
    public ProjectServiceImpl(ProjectRepository projects, UserRepository users, SourceFileRepository files, ReviewRepository reviews, Validation validation, ServiceCache cache) { this.projects = projects; this.users = users; this.files = files; this.reviews = reviews; this.validation = validation; this.cache = cache; }
    @Override @Transactional
    public ProjectResponse create(UUID owner, CreateProjectRequest q) {
        validation.validateCreateProject(q);
        // All ProgrammingLanguage values are enabled for file and snippet submissions.
        // Repository import requires its own ingestion pipeline and remains unsupported.
        if (q.uploadType() != UploadType.FILE && q.uploadType() != UploadType.SNIPPET) {
            throw bad("Only file and snippet projects are enabled; GitHub import is unsupported");
        }
        User user = users.findById(owner).filter(User::isEnabled).orElseThrow(ServiceSupport::missing);
        Project p = new Project();
        p.setUser(user); p.setProjectName(q.projectName().strip()); p.setDescription(q.description());
        p.setLanguage(q.language()); p.setUploadType(q.uploadType());
        projects.saveAndFlush(p);
        changed(owner,p.getId());
        return project(p);
    }
    private ProjectResponse load(UUID owner, UUID id) {
        return project(projects.findByIdAndUser_Id(id, owner).orElseThrow(ServiceSupport::missing));
    }
    private void changed(UUID owner, UUID id) {
        cache.changed(owner);
        cache.warmAfterCommit(owner, cache.key("project",id), CachePolicy.STANDARD,
                new TypeReference<ProjectResponse>() {}, () -> load(owner,id));
    }
    @Override public ProjectResponse get(UUID owner, UUID id) {
        return cache.read(owner,cache.key("project",id),CachePolicy.STANDARD,
                new TypeReference<ProjectResponse>() {}, () -> load(owner,id));
    }
    @Override public PageResponse<ProjectResponse> list(UUID owner, ProjectSearchRequest q) {
        validation.validateProjectSearch(q);
        var pg = page(q.page(),q.size());
        return cache.read(owner,cache.key("projects",q.search(),pg.getPageNumber(),pg.getPageSize()),
                CachePolicy.STANDARD,new TypeReference<PageResponse<ProjectResponse>>() {},
                () -> result((q.search() == null || q.search().isBlank()
                        ? projects.findByUser_Id(owner,pg)
                        : projects.findByUser_IdAndProjectNameContainingIgnoreCase(owner,q.search(),pg))
                        .map(ServiceSupport::project)));
    }
    @Override @Transactional
    public ProjectResponse update(UUID owner, UUID id, UpdateProjectRequest q) {
        validation.validateUpdateProject(q);
        Project p = projects.lockOwnedProject(id,owner).orElseThrow(ServiceSupport::missing);
        if(q.projectName()!=null) p.setProjectName(q.projectName().strip());
        if(q.description()!=null) p.setDescription(q.description());
        projects.saveAndFlush(p); changed(owner,id);
        return project(p);
    }
    @Override @Transactional
    public void delete(UUID owner, UUID id) {
        Project p = projects.lockOwnedProject(id,owner).orElseThrow(ServiceSupport::missing);
        if(files.countByProject_IdAndProject_User_Id(id,owner)>0 ||
                !reviews.findByProject_IdAndProject_User_Id(id,owner,PageRequest.of(0,1)).isEmpty())
            throw conflict("Remove unused files first; reviewed projects are retained");
        projects.delete(p); cache.changed(owner);
    }
}

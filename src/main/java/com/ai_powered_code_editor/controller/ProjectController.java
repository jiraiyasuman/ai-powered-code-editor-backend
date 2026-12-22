package com.ai_powered_code_editor.controller;

import com.ai_powered_code_editor.dto.request.*;
import com.ai_powered_code_editor.dto.response.*;
import com.ai_powered_code_editor.dto.common.PageResponse;
import com.ai_powered_code_editor.service.*;
import com.ai_powered_code_editor.util.Validation;
import com.ai_powered_code_editor.enums.*;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;
import static com.ai_powered_code_editor.controller.ControllerSupport.*;

@RestController
@RequestMapping("/api/v1/projects")
@PreAuthorize("hasRole('USER')")
public class ProjectController {
    private final ProjectService projects;
    private final Validation validation;

    public ProjectController(ProjectService projects, Validation validation) {
        this.projects=projects; this.validation=validation;
    }

    @PostMapping(consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ProjectResponse> create(@AuthenticationPrincipal Jwt jwt,
            @RequestBody CreateProjectRequest request) {
        UUID id=owner(jwt);
        validation.validateCreateProject(request);
        ProjectResponse response=projects.create(id,request);
        return ResponseEntity.created(java.net.URI.create("/api/v1/projects/"+response.id()))
                .cacheControl(CacheControl.noStore()).body(response);
    }

    @GetMapping
    public ResponseEntity<PageResponse<ProjectResponse>> list(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(name="search",required=false) String search,
            @RequestParam(name="page",defaultValue="0") int page,
            @RequestParam(name="size",defaultValue="20") int size) {
        UUID id=owner(jwt);
        ProjectSearchRequest request=new ProjectSearchRequest(search,page,size);
        validation.validateProjectSearch(request);
        return ok(projects.list(id,request));
    }

    @GetMapping("/{projectId}")
    public ResponseEntity<ProjectResponse> get(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("projectId") UUID projectId) {
        return ok(projects.get(owner(jwt),projectId));
    }

    @PatchMapping(value="/{projectId}",consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ProjectResponse> update(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("projectId") UUID projectId,@RequestBody UpdateProjectRequest request) {
        UUID id=owner(jwt);
        validation.validateUpdateProject(request);
        return ok(projects.update(id,projectId,request));
    }

    @DeleteMapping("/{projectId}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("projectId") UUID projectId) {
        projects.delete(owner(jwt),projectId);
        return noContent();
    }

}

package com.ai_powered_code_editor.service;

import com.ai_powered_code_editor.dto.request.*;
import com.ai_powered_code_editor.dto.response.*;
import com.ai_powered_code_editor.dto.common.PageResponse;
import java.util.*;

public interface ProjectService {
    ProjectResponse create(UUID owner, CreateProjectRequest request);
    ProjectResponse get(UUID owner, UUID projectId);
    PageResponse<ProjectResponse> list(UUID owner, ProjectSearchRequest request);
    ProjectResponse update(UUID owner, UUID projectId, UpdateProjectRequest request);
    void delete(UUID owner, UUID projectId);
}

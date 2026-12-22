package com.ai_powered_code_editor.service;

import com.ai_powered_code_editor.dto.request.*;
import com.ai_powered_code_editor.dto.response.*;
import com.ai_powered_code_editor.dto.common.PageResponse;
import java.util.*;

public interface SourceFileService {
    FileUploadResponse upload(UUID owner, UUID projectId, FileUploadRequest request);
    SourceFileResponse createSnippet(UUID owner, UUID projectId, CodeSnippetRequest request);
    SourceFileResponse get(UUID owner, UUID projectId, UUID fileId);
    PageResponse<SourceFileResponse> list(UUID owner, UUID projectId, int page, int size);
    void delete(UUID owner, UUID projectId, UUID fileId);
}

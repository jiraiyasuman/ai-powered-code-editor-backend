package com.ai_powered_code_editor.service;

import com.ai_powered_code_editor.dto.request.*;
import com.ai_powered_code_editor.dto.response.*;
import com.ai_powered_code_editor.dto.common.PageResponse;
import java.util.*;

public interface DocumentationService {
    AnalysisJobResponse generate(UUID owner,UUID reviewId,GenerateDocumentationRequest request);
    DocumentationResponse get(UUID owner,UUID documentationId);
    PageResponse<DocumentationResponse> list(UUID owner,UUID reviewId,int page,int size);
}

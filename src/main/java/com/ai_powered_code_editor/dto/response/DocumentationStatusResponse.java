package com.ai_powered_code_editor.dto.response;

import com.ai_powered_code_editor.enums.JobStatus;
import java.util.List;
import java.util.UUID;

public record DocumentationStatusResponse(
    UUID reviewId,
    JobStatus status,
    List<DocumentationResponse> documents
) {
}

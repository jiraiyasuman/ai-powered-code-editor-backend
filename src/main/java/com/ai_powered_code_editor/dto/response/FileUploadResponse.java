package com.ai_powered_code_editor.dto.response;

import java.util.List;
import java.util.UUID;

public record FileUploadResponse(
    UUID projectId,
    List<SourceFileResponse> files
) {
}

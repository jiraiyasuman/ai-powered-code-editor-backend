package com.ai_powered_code_editor.dto.response;

import com.ai_powered_code_editor.enums.ProgrammingLanguage;
import com.ai_powered_code_editor.enums.UploadType;
import java.time.Instant;
import java.util.UUID;

public record ProjectResponse(
    UUID id,
    String projectName,
    String description,
    ProgrammingLanguage language,
    UploadType uploadType,
    String repositoryUrl,
    Instant createdAt,
    Instant updatedAt
) {
}

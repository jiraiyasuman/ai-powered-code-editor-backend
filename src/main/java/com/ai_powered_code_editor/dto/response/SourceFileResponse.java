package com.ai_powered_code_editor.dto.response;

import com.ai_powered_code_editor.enums.ProgrammingLanguage;
import java.time.Instant;
import java.util.UUID;

/** Never expose storageKey or object-storage credentials. */
public record SourceFileResponse(
    UUID id,
    UUID projectId,
    String fileName,
    String relativePath,
    ProgrammingLanguage language,
    long fileSize,
    Instant createdAt
) {
}

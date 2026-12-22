package com.ai_powered_code_editor.dto.response;

import com.ai_powered_code_editor.enums.DocumentationType;
import java.time.Instant;
import java.util.UUID;

public record DocumentationResponse(
    UUID id,
    UUID reviewId,
    DocumentationType docType,
    String content,
    Instant createdAt
) {
}

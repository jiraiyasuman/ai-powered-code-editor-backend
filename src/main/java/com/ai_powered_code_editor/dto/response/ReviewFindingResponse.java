package com.ai_powered_code_editor.dto.response;

import com.ai_powered_code_editor.enums.FindingCategory;
import com.ai_powered_code_editor.enums.FindingSource;
import com.ai_powered_code_editor.enums.Severity;
import java.time.Instant;
import java.util.UUID;

public record ReviewFindingResponse(
    UUID id,
    UUID reviewId,
    UUID sourceFileId,
    String fileName,
    String toolName,
    String toolVersion,
    String ruleId,
    FindingSource source,
    FindingCategory category,
    Severity severity,
    String issue,
    String explanation,
    String suggestion,
    Integer lineNumber,
    Instant createdAt
) {
}

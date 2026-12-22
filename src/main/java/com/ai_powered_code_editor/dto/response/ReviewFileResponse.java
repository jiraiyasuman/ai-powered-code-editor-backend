package com.ai_powered_code_editor.dto.response;

import com.ai_powered_code_editor.enums.ProgrammingLanguage;
import java.util.UUID;

public record ReviewFileResponse(
    UUID reviewId,
    UUID sourceFileId,
    String fileName,
    String relativePath,
    ProgrammingLanguage language
) {
}

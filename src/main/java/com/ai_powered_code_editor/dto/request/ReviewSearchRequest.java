package com.ai_powered_code_editor.dto.request;

import com.ai_powered_code_editor.enums.ProgrammingLanguage;
import com.ai_powered_code_editor.enums.ReviewStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** Filter owned resources only; null page/size default to 0/20. */
public record ReviewSearchRequest(
    UUID projectId,
    ReviewStatus status,
    ProgrammingLanguage language,
    @Size(max = 200) String search,
    @Min(0) Integer page,
    @Min(1) @Max(100) Integer size
) {
}

package com.ai_powered_code_editor.dto.request;

import com.ai_powered_code_editor.enums.FindingCategory;
import com.ai_powered_code_editor.enums.FindingSource;
import com.ai_powered_code_editor.enums.Severity;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Null page/size default to 0/20. */
public record FindingSearchRequest(
    Severity severity,
    FindingCategory category,
    FindingSource source,
    @Min(0) Integer page,
    @Min(1) @Max(100) Integer size
) {
}

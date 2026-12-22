package com.ai_powered_code_editor.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/** Null page/size default to 0/20 in controller or service. */
public record ProjectSearchRequest(
    @Size(max = 150) String search,
    @Min(0) Integer page,
    @Min(1) @Max(100) Integer size
) {
}

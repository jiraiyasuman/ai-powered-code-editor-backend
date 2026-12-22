package com.ai_powered_code_editor.dto.request;

import com.ai_powered_code_editor.enums.DocumentationType;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;

public record GenerateDocumentationRequest(
    @NotEmpty @Size(max = 4) Set<@NotNull DocumentationType> docTypes
) {
}

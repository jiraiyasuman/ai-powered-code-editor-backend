package com.ai_powered_code_editor.dto.request;

import com.ai_powered_code_editor.enums.ProgrammingLanguage;
import com.ai_powered_code_editor.enums.UploadType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Service enforces enabled language and submission modes; Java, JavaScript and Python file/snippet. */
public record CreateProjectRequest(
    @NotBlank @Size(max = 150) String projectName,
    @Size(max = 4000) String description,
    @NotNull ProgrammingLanguage language,
    @NotNull UploadType uploadType
) {
}

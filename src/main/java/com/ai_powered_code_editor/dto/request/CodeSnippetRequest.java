package com.ai_powered_code_editor.dto.request;

import com.ai_powered_code_editor.enums.ProgrammingLanguage;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Service must also check actual UTF-8 byte size, extension and safe relative path. */
public record CodeSnippetRequest(
    @NotBlank @Size(max = 255) String fileName,
    @NotNull ProgrammingLanguage language,
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) @NotBlank @Size(max = 1048576) String code
) {
    @Override
    public String toString() {
        return "CodeSnippetRequest[redacted]";
    }
}

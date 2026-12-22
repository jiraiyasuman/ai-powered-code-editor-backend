package com.ai_powered_code_editor.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) @NotBlank @Size(max = 512) String token,
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) @NotBlank @Size(min = 8, max = 72) String newPassword
) {
    @Override
    public String toString() {
        return "ResetPasswordRequest[redacted]";
    }
}

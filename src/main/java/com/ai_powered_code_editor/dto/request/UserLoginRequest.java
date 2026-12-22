package com.ai_powered_code_editor.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UserLoginRequest(
    @NotBlank @Email @Size(max = 255) String email,
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) @NotBlank @Size(max = 72) String password
) {
    @Override
    public String toString() {
        return "UserLoginRequest[redacted]";
    }
}

package com.ai_powered_code_editor.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

/** PATCH: null means unchanged; service rejects blank values and verifies email changes. */
public record UpdateProfileRequest(
    @Size(min = 1, max = 100) String name,
    @Email @Size(min = 1, max = 255) String email
) {
    @Override
    public String toString() {
        return "UpdateProfileRequest[redacted]";
    }
}

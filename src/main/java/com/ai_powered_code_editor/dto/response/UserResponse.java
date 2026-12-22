package com.ai_powered_code_editor.dto.response;

import com.ai_powered_code_editor.enums.Role;
import java.time.Instant;
import java.util.UUID;

public record UserResponse(
    UUID id,
    String name,
    String email,
    Role role,
    boolean enabled,
    Instant createdAt,
    Instant updatedAt
) {
}

package com.ai_powered_code_editor.dto.request;

import jakarta.validation.constraints.Size;

/** PATCH: null means unchanged; empty description clears description; language and upload type remain immutable once snapshots exist. */
public record UpdateProjectRequest(
    @Size(min = 1, max = 150) String projectName,
    @Size(max = 4000) String description
) {
}

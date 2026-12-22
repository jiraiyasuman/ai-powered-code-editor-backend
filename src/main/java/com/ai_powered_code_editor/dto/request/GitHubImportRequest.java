package com.ai_powered_code_editor.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Deferred feature; URL allowlist and SSRF controls required in service; do not use arbitrary network fetching. */
public record GitHubImportRequest(
    @NotBlank @Size(max = 2048) String repositoryUrl,
    @Size(max = 255) String ref
) {
    @Override
    public String toString() {
        return "GitHubImportRequest[redacted]";
    }
}

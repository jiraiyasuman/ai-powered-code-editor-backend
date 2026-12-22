package com.ai_powered_code_editor.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/** Idempotency-Key is a separate HTTP header; validate ownership and duplicates before queueing. */
public record CreateReviewRequest(
    @NotEmpty @Size(max = 20) List<@NotNull UUID> sourceFileIds,
    @NotNull Boolean aiEnabled
) {
}

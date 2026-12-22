package com.ai_powered_code_editor.dto.response;

import com.ai_powered_code_editor.enums.ReviewStatus;
import java.time.Instant;
import java.util.UUID;

/** stage/errorCode are safe service-derived values; no internal errors or stack traces. */
public record ReviewStatusResponse(
    UUID reviewId,
    ReviewStatus status,
    String stage,
    String errorCode,
    Instant createdAt,
    Instant completedAt
) {
}

package com.ai_powered_code_editor.dto.response;

import com.ai_powered_code_editor.enums.ReviewStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ReviewSummaryResponse(
    UUID id,
    UUID projectId,
    ReviewStatus status,
    BigDecimal reviewScore,
    String summary,
    String scoreVersion,
    Instant createdAt,
    Instant completedAt
) {
}

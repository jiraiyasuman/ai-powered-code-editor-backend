package com.ai_powered_code_editor.dto.response;

import com.ai_powered_code_editor.enums.ReviewStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReviewDetailResponse(
    UUID id,
    UUID projectId,
    ReviewStatus status,
    BigDecimal reviewScore,
    String summary,
    String scoreVersion,
    ReviewCoverageResponse coverage,
    List<ReviewFileResponse> files,
    String errorCode,
    Instant createdAt,
    Instant completedAt
) {
}

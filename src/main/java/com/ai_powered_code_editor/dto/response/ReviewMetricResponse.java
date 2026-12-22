package com.ai_powered_code_editor.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Null sourceFileId denotes aggregate metrics; null metric denotes unavailable result. */
public record ReviewMetricResponse(
    UUID id,
    UUID reviewId,
    UUID sourceFileId,
    Integer totalLines,
    Integer classCount,
    Integer functionCount,
    Integer cyclomaticComplexity,
    BigDecimal maintainabilityIndex,
    BigDecimal avgFunctionLength,
    String algorithmVersion,
    Instant createdAt
) {
}

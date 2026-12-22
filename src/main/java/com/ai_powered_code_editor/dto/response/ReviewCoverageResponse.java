package com.ai_powered_code_editor.dto.response;

import java.util.List;

/** Explicit allowlisted projection of review.coverage JSONB; map keys in mapper/service. */
public record ReviewCoverageResponse(
    Integer totalFileCount,
    Integer analyzedFileCount,
    String staticStatus,
    String aiStatus,
    List<ToolCoverageResponse> tools
) {
}

package com.ai_powered_code_editor.dto.response;

import com.ai_powered_code_editor.enums.ReviewStatus;
import java.util.UUID;

/** HTTP 202 response after durable queue transaction. */
public record ReviewAcceptedResponse(
    UUID reviewId,
    ReviewStatus status,
    String statusUrl
) {
}

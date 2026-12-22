package com.ai_powered_code_editor.service;

import com.ai_powered_code_editor.dto.request.*;
import com.ai_powered_code_editor.dto.response.*;
import com.ai_powered_code_editor.dto.common.PageResponse;
import java.util.*;

public interface ReviewService {
    ReviewAcceptedResponse create(UUID owner, UUID projectId, String idempotencyKey, CreateReviewRequest request);
    ReviewDetailResponse get(UUID owner, UUID reviewId);
    ReviewStatusResponse status(UUID owner, UUID reviewId);
    PageResponse<ReviewSummaryResponse> list(UUID owner, ReviewSearchRequest request);
}

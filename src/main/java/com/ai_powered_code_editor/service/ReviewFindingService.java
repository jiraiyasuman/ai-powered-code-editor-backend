package com.ai_powered_code_editor.service;

import com.ai_powered_code_editor.dto.request.*;
import com.ai_powered_code_editor.dto.response.*;
import com.ai_powered_code_editor.dto.common.PageResponse;
import java.util.*;

public interface ReviewFindingService {
    ReviewFindingResponse get(UUID owner,UUID findingId);
    PageResponse<ReviewFindingResponse> list(UUID owner,UUID reviewId,FindingSearchRequest request);
}

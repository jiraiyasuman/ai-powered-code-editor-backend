package com.ai_powered_code_editor.service;

import com.ai_powered_code_editor.dto.request.*;
import com.ai_powered_code_editor.dto.response.*;
import com.ai_powered_code_editor.dto.common.PageResponse;
import java.util.*;

public interface ReviewFileService {
    PageResponse<ReviewFileResponse> list(UUID owner,UUID reviewId,int page,int size);
}

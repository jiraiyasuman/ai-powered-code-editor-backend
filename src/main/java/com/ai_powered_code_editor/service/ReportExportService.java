package com.ai_powered_code_editor.service;

import com.ai_powered_code_editor.dto.request.*;
import com.ai_powered_code_editor.dto.response.*;
import com.ai_powered_code_editor.dto.common.PageResponse;
import java.util.*;

public interface ReportExportService {
    ReportExportResponse create(UUID owner,UUID reviewId,CreateReportExportRequest request);
    ReportExportResponse get(UUID owner,UUID exportId);
    PageResponse<ReportExportResponse> list(UUID owner,UUID reviewId,int page,int size);
    byte[] download(UUID owner,UUID exportId);
}

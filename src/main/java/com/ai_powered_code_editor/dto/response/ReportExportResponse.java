package com.ai_powered_code_editor.dto.response;

import com.ai_powered_code_editor.enums.ExportStatus;
import com.ai_powered_code_editor.enums.ReportFormat;
import java.time.Instant;
import java.util.UUID;

/** downloadUrl is an authorized application endpoint, not an exposed private object key. */
public record ReportExportResponse(
    UUID id,
    UUID reviewId,
    ReportFormat format,
    ExportStatus status,
    String downloadUrl,
    Instant createdAt
) {
}

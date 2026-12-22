package com.ai_powered_code_editor.dto.request;

import com.ai_powered_code_editor.enums.ReportFormat;
import jakarta.validation.constraints.NotNull;

/** MVP enables PDF; service rejects unavailable formats. */
public record CreateReportExportRequest(
    @NotNull ReportFormat format
) {
}

package com.ai_powered_code_editor.dto.response;

import com.ai_powered_code_editor.enums.JobStatus;
import com.ai_powered_code_editor.enums.JobType;
import java.util.UUID;

/** Safe asynchronous acknowledgment only. No worker lease, claim token, payload or raw errors. */
public record AnalysisJobResponse(
    UUID id,
    UUID reviewId,
    JobType jobType,
    JobStatus status
) {
}

package com.ai_powered_code_editor.dto.internal;

import java.time.Instant;
import java.util.UUID;

import com.ai_powered_code_editor.enums.JobStatus;
import com.ai_powered_code_editor.enums.JobType;

public record AnalysisJobSnapshot(
		UUID id,
		UUID reviewId,
		JobType jobType,
		JobStatus jobStatus,
		int attempts,
		Instant availableAt,
		Instant leaseUntil,
		Instant createdAt
		) {
}

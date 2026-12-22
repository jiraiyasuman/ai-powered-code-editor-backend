package com.ai_powered_code_editor.dto.internal;

import java.time.Instant;
import java.util.UUID;

public record AuditLogSnapshot(
		UUID id,
		UUID userId,
		String action,
		String entityType,
		UUID entityId,
		Instant createAt
		) {

}

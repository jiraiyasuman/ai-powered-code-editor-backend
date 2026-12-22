package com.ai_powered_code_editor.dto.common;

import java.util.List;

public record ApiErrorResponse(
		int status,
		String title,
		String detail,
		String code,
		String correlationId,
		List<FieldErrorResponse> fieldErrorResponses
		) {

}

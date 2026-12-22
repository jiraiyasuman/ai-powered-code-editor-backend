package com.ai_powered_code_editor.dto.common;

import java.util.List;

public record PageResponse<T>(
		List<T> content,
	    int page,
	    int size,
	    long totalElements,
	    int totalPages,
	    boolean last
		) {

}

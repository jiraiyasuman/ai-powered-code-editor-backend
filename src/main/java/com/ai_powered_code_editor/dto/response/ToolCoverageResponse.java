package com.ai_powered_code_editor.dto.response;


public record ToolCoverageResponse(
    String toolName,
    String toolVersion,
    String status,
    Integer analyzedFileCount,
    Integer totalFileCount
) {
}

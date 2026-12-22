package com.ai_powered_code_editor.service;

import com.ai_powered_code_editor.dto.common.PageResponse;
import java.time.Instant;
import java.util.UUID;

public interface AuditLogService {
    record AuditEntry(UUID id,String action,String entityType,UUID entityId,Instant createdAt) {}
    void record(UUID owner,String action,String entityType,UUID entityId);
    PageResponse<AuditEntry> list(UUID owner,int page,int size);
}

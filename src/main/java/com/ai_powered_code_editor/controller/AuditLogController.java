package com.ai_powered_code_editor.controller;

import com.ai_powered_code_editor.dto.request.*;
import com.ai_powered_code_editor.dto.response.*;
import com.ai_powered_code_editor.dto.common.PageResponse;
import com.ai_powered_code_editor.service.*;
import com.ai_powered_code_editor.util.Validation;
import com.ai_powered_code_editor.enums.*;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;
import static com.ai_powered_code_editor.controller.ControllerSupport.*;

@RestController
@RequestMapping("/api/v1/users/me/audit-logs")
@PreAuthorize("hasRole('USER')")
public class AuditLogController {
    private final AuditLogService audit;
    private final Validation validation;

    public AuditLogController(AuditLogService audit, Validation validation) {
        this.audit=audit; this.validation=validation;
    }

    // Owner's read-only history. No public record/update/delete operations.
    @GetMapping
    public ResponseEntity<PageResponse<AuditLogService.AuditEntry>> list(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(name="page",defaultValue="0") int page,
            @RequestParam(name="size",defaultValue="20") int size) {
        UUID id=owner(jwt);
        paging(validation,page,size);
        return ok(audit.list(id,page,size));
    }

}

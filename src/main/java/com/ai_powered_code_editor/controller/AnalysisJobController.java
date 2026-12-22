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
@RequestMapping("/api/v1")
@PreAuthorize("hasRole('USER')")
public class AnalysisJobController {
    private final AnalysisJobService jobs;
    private final Validation validation;

    public AnalysisJobController(AnalysisJobService jobs, Validation validation) {
        this.jobs=jobs; this.validation=validation;
    }

    @GetMapping("/jobs/{jobId}")
    public ResponseEntity<AnalysisJobResponse> get(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("jobId") UUID jobId) {
        return ok(jobs.get(owner(jwt),jobId));
    }

    @GetMapping("/reviews/{reviewId}/jobs")
    public ResponseEntity<PageResponse<AnalysisJobResponse>> list(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("reviewId") UUID reviewId,
            @RequestParam(name="page",defaultValue="0") int page,
            @RequestParam(name="size",defaultValue="20") int size) {
        UUID id=owner(jwt);
        paging(validation,page,size);
        return ok(jobs.list(id,reviewId,page,size));
    }
    // No public claim/renew/complete/fail endpoints. These are internal worker calls only.

}

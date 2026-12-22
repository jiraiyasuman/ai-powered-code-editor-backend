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
public class ReviewFindingController {
    private final ReviewFindingService findings;
    private final Validation validation;

    public ReviewFindingController(ReviewFindingService findings, Validation validation) {
        this.findings=findings; this.validation=validation;
    }

    @GetMapping("/reviews/{reviewId}/findings")
    public ResponseEntity<PageResponse<ReviewFindingResponse>> list(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("reviewId") UUID reviewId,
            @RequestParam(name="severity",required=false) Severity severity,
            @RequestParam(name="category",required=false) FindingCategory category,
            @RequestParam(name="source",required=false) FindingSource source,
            @RequestParam(name="page",defaultValue="0") int page,
            @RequestParam(name="size",defaultValue="20") int size) {
        UUID id=owner(jwt);
        FindingSearchRequest request=new FindingSearchRequest(severity,category,source,page,size);
        validation.validateFindingSearch(request);
        return ok(findings.list(id,reviewId,request));
    }

    @GetMapping("/findings/{findingId}")
    public ResponseEntity<ReviewFindingResponse> get(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("findingId") UUID findingId) {
        return ok(findings.get(owner(jwt),findingId));
    }

}

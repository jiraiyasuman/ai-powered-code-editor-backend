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
public class DocumentationController {
    private final DocumentationService docs;
    private final Validation validation;

    public DocumentationController(DocumentationService docs, Validation validation) {
        this.docs=docs; this.validation=validation;
    }

    @PostMapping(value="/reviews/{reviewId}/documentation",consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AnalysisJobResponse> generate(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("reviewId") UUID reviewId,@RequestBody GenerateDocumentationRequest request) {
        UUID id=owner(jwt);
        validation.validateGenerateDocumentation(request);
        AnalysisJobResponse response=docs.generate(id,reviewId,request);
        return ResponseEntity.accepted().location(java.net.URI.create("/api/v1/jobs/"+response.id()))
                .cacheControl(CacheControl.noStore()).body(response);
    }

    @GetMapping("/reviews/{reviewId}/documentation")
    public ResponseEntity<PageResponse<DocumentationResponse>> list(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("reviewId") UUID reviewId,
            @RequestParam(name="page",defaultValue="0") int page,
            @RequestParam(name="size",defaultValue="20") int size) {
        UUID id=owner(jwt);
        paging(validation,page,size);
        return ok(docs.list(id,reviewId,page,size));
    }

    @GetMapping("/documentation/{documentationId}")
    public ResponseEntity<DocumentationResponse> get(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("documentationId") UUID documentationId) {
        return ok(docs.get(owner(jwt),documentationId));
    }

}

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
public class ReportExportController {
    private final ReportExportService exports;
    private final Validation validation;

    public ReportExportController(ReportExportService exports, Validation validation) {
        this.exports=exports; this.validation=validation;
    }

    @PostMapping(value="/reviews/{reviewId}/exports",consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ReportExportResponse> create(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("reviewId") UUID reviewId,@RequestBody CreateReportExportRequest request) {
        UUID id=owner(jwt);
        validation.validateCreateReportExport(request);
        ReportExportResponse response=exports.create(id,reviewId,request);
        return ResponseEntity.accepted().location(java.net.URI.create("/api/v1/exports/"+response.id()))
                .cacheControl(CacheControl.noStore()).body(response);
    }

    @GetMapping("/reviews/{reviewId}/exports")
    public ResponseEntity<PageResponse<ReportExportResponse>> list(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("reviewId") UUID reviewId,
            @RequestParam(name="page",defaultValue="0") int page,
            @RequestParam(name="size",defaultValue="20") int size) {
        UUID id=owner(jwt);
        paging(validation,page,size);
        return ok(exports.list(id,reviewId,page,size));
    }

    @GetMapping("/exports/{exportId}")
    public ResponseEntity<ReportExportResponse> get(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("exportId") UUID exportId) {
        return ok(exports.get(owner(jwt),exportId));
    }

    @GetMapping(value="/exports/{exportId}/download",produces=MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> download(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("exportId") UUID exportId) {
        // The service rechecks owner + COMPLETED status in PostgreSQL; no raw storage key.
        byte[] pdf=exports.download(owner(jwt),exportId);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .contentLength(pdf.length).cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options","nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment()
                        .filename("review-report-"+exportId+".pdf").build().toString())
                .body(pdf);
    }

}

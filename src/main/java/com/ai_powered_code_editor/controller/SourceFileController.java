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
@RequestMapping("/api/v1/projects/{projectId}")
@PreAuthorize("hasRole('USER')")
public class SourceFileController {
    private final SourceFileService files;
    private final Validation validation;

    public SourceFileController(SourceFileService files, Validation validation) {
        this.files=files; this.validation=validation;
    }

    @PostMapping(value="/files",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<FileUploadResponse> upload(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("projectId") UUID projectId,
            @RequestParam("files") java.util.List<org.springframework.web.multipart.MultipartFile> uploads) {
        UUID id=owner(jwt);
        FileUploadRequest request=new FileUploadRequest(uploads);
        validation.validateFileUpload(request);
        // Service validates again against the owned project's real language and actual byte content.
        return created(files.upload(id,projectId,request));
    }

    @PostMapping(value="/snippets",consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SourceFileResponse> snippet(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("projectId") UUID projectId,@RequestBody CodeSnippetRequest request) {
        UUID id=owner(jwt);
        validation.validateCodeSnippet(request);
        SourceFileResponse response=files.createSnippet(id,projectId,request);
        return ResponseEntity.created(java.net.URI.create("/api/v1/projects/"+projectId+"/files/"+response.id()))
                .cacheControl(CacheControl.noStore()).body(response);
    }

    @GetMapping("/files")
    public ResponseEntity<PageResponse<SourceFileResponse>> list(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("projectId") UUID projectId,
            @RequestParam(name="page",defaultValue="0") int page,
            @RequestParam(name="size",defaultValue="20") int size) {
        UUID id=owner(jwt);
        paging(validation,page,size);
        return ok(files.list(id,projectId,page,size));
    }

    @GetMapping("/files/{fileId}")
    public ResponseEntity<SourceFileResponse> get(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("projectId") UUID projectId,@PathVariable("fileId") UUID fileId) {
        return ok(files.get(owner(jwt),projectId,fileId));
    }

    @DeleteMapping("/files/{fileId}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("projectId") UUID projectId,@PathVariable("fileId") UUID fileId) {
        files.delete(owner(jwt),projectId,fileId);
        return noContent();
    }

}

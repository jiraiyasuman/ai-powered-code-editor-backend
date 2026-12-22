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
@RequestMapping("/api/v1/reviews/{reviewId}/files")
@PreAuthorize("hasRole('USER')")
public class ReviewFileController {
    private final ReviewFileService files;
    private final Validation validation;

    public ReviewFileController(ReviewFileService files, Validation validation) {
        this.files=files; this.validation=validation;
    }

    @GetMapping
    public ResponseEntity<PageResponse<ReviewFileResponse>> list(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("reviewId") UUID reviewId,
            @RequestParam(name="page",defaultValue="0") int page,
            @RequestParam(name="size",defaultValue="20") int size) {
        UUID id=owner(jwt);
        paging(validation,page,size);
        return ok(files.list(id,reviewId,page,size));
    }

}

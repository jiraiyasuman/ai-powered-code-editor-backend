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
public class ReviewController {
    private final ReviewService reviews;
    private final Validation validation;

    public ReviewController(ReviewService reviews, Validation validation) {
        this.reviews=reviews; this.validation=validation;
    }

    @PostMapping(value="/projects/{projectId}/reviews",consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ReviewAcceptedResponse> create(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("projectId") UUID projectId,
            @RequestHeader(name="Idempotency-Key",required=false) String key,
            @RequestBody CreateReviewRequest request) {
        UUID id=owner(jwt);
        validation.validateIdempotencyKey(key);
        validation.validateCreateReview(request);
        ReviewAcceptedResponse response=reviews.create(id,projectId,key,request);
        return ResponseEntity.accepted()
                .location(java.net.URI.create("/api/v1/reviews/"+response.reviewId()+"/status"))
                .cacheControl(CacheControl.noStore()).body(response);
    }

    @GetMapping("/reviews")
    public ResponseEntity<PageResponse<ReviewSummaryResponse>> list(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(name="projectId",required=false) UUID projectId,
            @RequestParam(name="status",required=false) ReviewStatus status,
            @RequestParam(name="language",required=false) ProgrammingLanguage language,
            @RequestParam(name="search",required=false) String search,
            @RequestParam(name="page",defaultValue="0") int page,
            @RequestParam(name="size",defaultValue="20") int size) {
        UUID id=owner(jwt);
        ReviewSearchRequest request=new ReviewSearchRequest(projectId,status,language,search,page,size);
        validation.validateReviewSearch(request);
        return ok(reviews.list(id,request));
    }

    @GetMapping("/reviews/{reviewId}")
    public ResponseEntity<ReviewDetailResponse> get(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("reviewId") UUID reviewId) {
        return ok(reviews.get(owner(jwt),reviewId));
    }

    @GetMapping("/reviews/{reviewId}/status")
    public ResponseEntity<ReviewStatusResponse> status(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("reviewId") UUID reviewId) {
        return ok(reviews.status(owner(jwt),reviewId));
    }

}

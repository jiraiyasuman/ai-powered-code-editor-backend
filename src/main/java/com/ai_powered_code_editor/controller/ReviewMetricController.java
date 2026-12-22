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
@RequestMapping("/api/v1/reviews/{reviewId}/metrics")
@PreAuthorize("hasRole('USER')")
public class ReviewMetricController {
    private final ReviewMetricService metrics;

    public ReviewMetricController(ReviewMetricService metrics) {
        this.metrics=metrics;
    }

    @GetMapping
    public ResponseEntity<ReviewMetricsResponse> get(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("reviewId") UUID reviewId) {
        return ok(metrics.get(owner(jwt),reviewId));
    }

}

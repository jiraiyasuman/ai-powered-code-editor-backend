package com.ai_powered_code_editor.service.support;

import com.ai_powered_code_editor.dto.common.PageResponse;
import com.ai_powered_code_editor.dto.response.*;
import com.ai_powered_code_editor.entity.*;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

public final class ServiceSupport {
    private ServiceSupport() {}
    public static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Resource not found");
    }
    public static ResponseStatusException conflict(String detail) {
        return new ResponseStatusException(HttpStatus.CONFLICT, detail);
    }
    public static ResponseStatusException bad(String detail) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, detail);
    }
    public static PageRequest page(Integer page, Integer size) {
        return PageRequest.of(page == null ? 0 : page, size == null ? 20 : size,
                Sort.by(Sort.Direction.DESC, "createdAt", "id"));
    }
    public static PageRequest linkPage(Integer page, Integer size) {
        return PageRequest.of(page == null ? 0 : page, size == null ? 20 : size,
                Sort.by("id.sourceFileId"));
    }
    public static <T> PageResponse<T> result(Page<T> p) {
        return new PageResponse<>(p.getContent(), p.getNumber(), p.getSize(),
                p.getTotalElements(), p.getTotalPages(), p.isLast());
    }
    public static ProjectResponse project(Project p) {
        return new ProjectResponse(p.getId(),p.getProjectName(),p.getDescription(),p.getLanguage(),
                p.getUploadType(),p.getRepositoryUrl(),p.getCreatedAt(),p.getUpdatedAt());
    }
    public static UserResponse user(User u) {
        return new UserResponse(u.getId(),u.getName(),u.getEmail(),u.getRole(),u.isEnabled(),
                u.getCreatedAt(),u.getUpdatedAt());
    }
    public static SourceFileResponse file(SourceFile f) {
        return new SourceFileResponse(f.getId(),f.getProject().getId(),f.getFileName(),
                f.getRelativePath(),f.getLanguage(),f.getFileSize(),f.getCreatedAt());
    }
    public static ReviewFileResponse link(ReviewFile f) {
        var s = f.getSourceFile();
        return new ReviewFileResponse(f.getReview().getId(),s.getId(),s.getFileName(),
                s.getRelativePath(),s.getLanguage());
    }
    public static ReviewSummaryResponse review(Review r) {
        return new ReviewSummaryResponse(r.getId(),r.getProject().getId(),r.getStatus(),
                r.getReviewScore(),r.getSummary(),r.getScoreVersion(),r.getCreatedAt(),r.getCompletedAt());
    }
    public static ReviewStatusResponse status(Review r) {
        return new ReviewStatusResponse(r.getId(),r.getStatus(),r.getStatus().name(),
                r.getStatus().name().equals("FAILED") ? "ANALYSIS_FAILED" : null,
                r.getCreatedAt(),r.getCompletedAt());
    }
    public static ReviewFindingResponse finding(ReviewFinding f) {
        var link = f.getReviewFile();
        return new ReviewFindingResponse(f.getId(),link.getReview().getId(),link.getSourceFile().getId(),
                link.getSourceFile().getFileName(),f.getToolName(),f.getToolVersion(),f.getRuleId(),
                f.getSource(),f.getCategory(),f.getSeverity(),f.getIssue(),f.getExplanation(),
                f.getSuggestion(),f.getLineNumber(),f.getCreatedAt());
    }
    public static ReviewMetricResponse metric(ReviewMetric m) {
        return new ReviewMetricResponse(m.getId(),m.getReview().getId(),m.getSourceFileId(),m.getTotalLines(),
                m.getClassCount(),m.getFunctionCount(),m.getCyclomaticComplexity(),m.getMaintainabilityIndex(),
                m.getAvgFunctionLength(),m.getAlgorithmVersion(),m.getCreatedAt());
    }
    public static DocumentationResponse doc(Documentation d) {
        return new DocumentationResponse(d.getId(),d.getReview().getId(),d.getDocType(),d.getContent(),d.getCreatedAt());
    }
    public static ReportExportResponse report(ReportExport e) {
        String url = e.getStatus().name().equals("COMPLETED") ? "/api/v1/exports/" + e.getId() + "/download" : null;
        return new ReportExportResponse(e.getId(),e.getReview().getId(),e.getFormat(),e.getStatus(),url,e.getCreatedAt());
    }
    public static AnalysisJobResponse job(AnalysisJob j) {
        return new AnalysisJobResponse(j.getId(),j.getReview().getId(),j.getJobType(),j.getStatus());
    }
}

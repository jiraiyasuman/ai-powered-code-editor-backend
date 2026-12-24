package com.ai_powered_code_editor.service;

import com.ai_powered_code_editor.dto.common.PageResponse;
import com.ai_powered_code_editor.dto.response.*;
import com.ai_powered_code_editor.enums.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

public interface AnalysisJobService {
    AnalysisJobResponse get(UUID owner, UUID jobId);
    PageResponse<AnalysisJobResponse> list(UUID owner, UUID reviewId, int page, int size);

    // Worker-only contract. Never bind these types to public HTTP requests.
    record SourceInput(UUID id, String fileName, String storageKey) {}
    record Claim(UUID jobId, UUID reviewId, UUID token, JobType type,
                 Instant leaseUntil, Map<String,Object> payload, List<SourceInput> files) {}
    record FindingResult(UUID sourceFileId, FindingSource source, String toolName, String toolVersion,
                         String ruleId, FindingCategory category, Severity severity, String issue,
                         String explanation, String suggestion, Integer lineNumber, String fingerprint) {}
    record MetricResult(UUID sourceFileId, Integer totalLines, Integer classCount, Integer functionCount,
                        Integer cyclomaticComplexity, BigDecimal maintainabilityIndex,
                        BigDecimal avgFunctionLength, String algorithmVersion) {}
    record ReviewResult(ReviewStatus status, BigDecimal score, String summary, String scoreVersion,
                        int analyzedFiles, String staticStatus, String aiStatus,
                        List<FindingResult> findings, List<MetricResult> metrics) {}

    Optional<Claim> claimNext();
    Optional<Claim> claimNextReview();
    Optional<Claim> claimNextArtifact();

    // Immutable, owner-fenced snapshot; no entities/lazy proxies or source bytes.
    record ExportSnapshot(String projectName, ReviewSummaryResponse review,
                          ReviewMetricResponse aggregate, List<ReviewMetricResponse> fileMetrics,
                          List<ReviewFindingResponse> findings, long totalFindings,
                          List<DocumentationResponse> documents, List<SourceInput> files) {}
    ExportSnapshot exportSnapshot(UUID jobId, UUID token);

    void renew(UUID jobId, UUID token);
    void completeReview(UUID jobId, UUID token, ReviewResult result);
    void completeDocumentation(UUID jobId, UUID token, Map<DocumentationType,String> documents);
    void completeExport(UUID jobId, UUID token, byte[] pdf);
    void fail(UUID jobId, UUID token, boolean retryable);
}

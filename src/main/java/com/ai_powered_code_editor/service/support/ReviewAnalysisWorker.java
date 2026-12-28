package com.ai_powered_code_editor.service.support;

import com.ai_powered_code_editor.enums.ReviewStatus;
import com.ai_powered_code_editor.service.AnalysisJobService;
import com.ai_powered_code_editor.service.AnalysisJobService.*;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.stereotype.Component;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
@ConditionalOnProperty(name="app.analysis.worker-enabled",havingValue="true",matchIfMissing=true)
public class ReviewAnalysisWorker {
    private static final Logger log=LoggerFactory.getLogger(ReviewAnalysisWorker.class);
    private final AnalysisJobService jobs;
    private final PrivateStorage storage;
    private final LanguageAnalyzerFactory analyzers;
    private final AiReviewAnalyzer ai;
    private final ThreadPoolTaskScheduler scheduler;
    private final boolean allowAi;

    public ReviewAnalysisWorker(AnalysisJobService jobs,PrivateStorage storage,LanguageAnalyzerFactory analyzers,
        AiReviewAnalyzer ai,@Qualifier("analysisWorkerScheduler") ThreadPoolTaskScheduler scheduler,
        @Value("${app.analysis.ai-enabled:true}") boolean allowAi) {
        this.jobs=jobs;this.storage=storage;this.analyzers=analyzers;this.ai=ai;
        this.scheduler=scheduler;this.allowAi=allowAi;
        log.info("Review analysis worker enabled");
    }

    @Scheduled(fixedDelayString="${app.analysis.poll-delay-ms:2000}",scheduler="analysisWorkerScheduler")
    public void poll() {
        try { jobs.claimNextReview().ifPresent(this::process); }
        catch (Exception e) { log.warn("Review worker polling failed ({})",e.getClass().getSimpleName()); }
    }

    private void process(Claim claim) {
        log.info("Review processing started: jobId={} reviewId={}",claim.jobId(),claim.reviewId());
        var lost=new AtomicBoolean(false);
        var heartbeat=scheduler.scheduleAtFixedRate(()->{
            try { jobs.renew(claim.jobId(),claim.token()); }
            catch(Exception e) { lost.set(true);log.warn("Review lease renewal failed: jobId={}",claim.jobId()); }
        },Duration.ofSeconds(30));
        try {
            ReviewResult result=analyze(claim,lost);
            heartbeat.cancel(false);
            if(lost.get()) throw new IllegalStateException("Lease lost");
            jobs.renew(claim.jobId(),claim.token());
            jobs.completeReview(claim.jobId(),claim.token(),result);
            log.info("Review published: reviewId={} status={} findings={}",claim.reviewId(),result.status(),result.findings().size());
        } catch(Exception | StackOverflowError e) {
            heartbeat.cancel(false);
            log.warn("Review processing failed: jobId={} errorType={}",claim.jobId(),e.getClass().getSimpleName());
            log.debug(
            	    "Review failure diagnostic: jobId={}",
            	    claim.jobId(),
            	    e
            	);
            if(!lost.get()) {
                try { jobs.fail(claim.jobId(),claim.token(),true); }
                catch(Exception ignored) { log.warn("Could not finalize failed claim; lease recovery will retry"); }
            }
        } finally { heartbeat.cancel(false); }
    }

    ReviewResult analyze(Claim claim,AtomicBoolean lost) {
        if(claim.files().isEmpty()) throw new IllegalStateException("Review has no files");
        boolean requested=Boolean.TRUE.equals(claim.payload().get("aiEnabled"));
        int parsed=0, staticComplete=0, aiDone=0, aiAttempts=0, totalLines=0, classes=0, calls=0, complexity=0, callableLines=0;
        var findings=new LinkedHashMap<String,FindingResult>();
        var metrics=new ArrayList<MetricResult>();
        var diagnostics=new LinkedHashMap<String,Integer>();
        boolean providerBlocked=false;
        for(var file:claim.files()) {
            if(lost.get() || Thread.currentThread().isInterrupted()) throw new IllegalStateException("Worker interrupted");
            String code;
            try { code=new String(storage.read(file.storageKey()),StandardCharsets.UTF_8); }
            catch(RuntimeException e) {
                log.warn("Private source read failed: reviewId={} reason=CHECK_PERSISTENT_STORAGE",claim.reviewId());
                throw e;
            }
            JavaReviewAnalyzer.Result result;
            try { result=analyzers.analyze(file.id(),file.fileName(),code); }
            catch(RuntimeException e) {
                if(Thread.currentThread().isInterrupted()) throw e;
                diagnostics.merge("STATIC_PARSER_UNAVAILABLE",1,Integer::sum);
                log.warn("Static parser unavailable: reviewId={} language={} errorType={}",claim.reviewId(),LanguageAnalyzerFactory.languageOf(file.fileName()),e.getClass().getSimpleName());
                int lines=Math.toIntExact(code.lines().count());
                metrics.add(new MetricResult(file.id(),lines,null,null,null,null,null,"parser-unavailable"));
                totalLines+=lines;
                if(requested) diagnostics.merge("AI_SKIPPED_STATIC_FAILURE",1,Integer::sum);
                continue;
            }
            var m=result.metric(); metrics.add(m);totalLines+=m.totalLines();
            result.findings().forEach(f->findings.putIfAbsent(f.fingerprint(),f));
            if(!result.parsed()) diagnostics.merge("STATIC_SYNTAX_REJECTED",1,Integer::sum);
            else if(result.truncated()) diagnostics.merge("STATIC_COVERAGE_LIMIT",1,Integer::sum);
            if(result.parsed()) {
                parsed++; if(!result.truncated()) staticComplete++;
                classes+=m.classCount();calls+=m.functionCount();complexity+=m.cyclomaticComplexity();callableLines+=result.callableLines();
            }
            // Bound remote workload; omitted files are reflected in coverage.
            if(requested && allowAi && !providerBlocked && result.parsed() && code.length()<=16000 && aiAttempts<4) {
                aiAttempts++;
                try {
                    ai.analyze(file.id(),LanguageAnalyzerFactory.languageOf(file.fileName()),code).forEach(f->findings.putIfAbsent(f.fingerprint(),f));
                    aiDone++;
                } catch(Exception e) {
                    String reason=AiReviewAnalyzer.failureReason(e);
                    diagnostics.merge(reason,1,Integer::sum);
                    log.warn("AI review unavailable: reviewId={} reason={} errorType={}",claim.reviewId(),reason,e.getClass().getSimpleName());
                    if(Set.of("AI_AUTH_FAILED","AI_QUOTA_EXHAUSTED","AI_REQUEST_REJECTED","AI_MODEL_UNAVAILABLE").contains(reason))
                        providerBlocked=true;
                }
            } else if(requested) {
                String reason=!allowAi?"AI_DISABLED":providerBlocked?"AI_PROVIDER_BLOCKED":!result.parsed()?"AI_SKIPPED_SYNTAX":code.length()>16000?"AI_FILE_SIZE_LIMIT":"AI_FILE_COUNT_LIMIT";
                diagnostics.merge(reason,1,Integer::sum);
            }
        }
        int size=claim.files().size();
        String staticStatus=staticComplete==size?"COMPLETED":parsed==0?"FAILED":"PARTIAL";
        String aiStatus=!requested||!allowAi?"SKIPPED":aiDone==size?"COMPLETED":aiDone>0?"PARTIAL":aiAttempts>0?"FAILED":"SKIPPED";
        ReviewStatus status=staticStatus.equals("COMPLETED") && (!requested || aiStatus.equals("COMPLETED"))
            ? ReviewStatus.COMPLETED:ReviewStatus.PARTIAL;
        metrics.add(new MetricResult(null,totalLines,parsed==0?null:classes,parsed==0?null:calls,parsed==0?null:complexity,
            null,JavaReviewAnalyzer.average(callableLines,calls),"multi-ast-v1"));
        String summary="Static analysis parsed "+parsed+" of "+size+" files. Static status: "+staticStatus
            +". AI status: "+aiStatus+" ("+aiDone+" of "+size+" files). Findings: "+findings.size()
            +". Score is a rule-based heuristic, not a guarantee of correctness; AI findings require verification."
            +(diagnostics.isEmpty()?"":" Diagnostics: "+diagnostics+".");
        return new ReviewResult(status,parsed==0?null:JavaReviewAnalyzer.score(findings.values()),summary,"review-rules-v1",
            parsed,staticStatus,aiStatus,List.copyOf(findings.values()),metrics);
    }
}

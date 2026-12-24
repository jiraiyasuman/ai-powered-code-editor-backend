package com.ai_powered_code_editor.service.support;

import com.ai_powered_code_editor.service.AnalysisJobService;
import com.ai_powered_code_editor.service.AnalysisJobService.Claim;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.stereotype.Component;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
@ConditionalOnProperty(name="app.analysis.artifact-worker-enabled",havingValue="true",matchIfMissing=true)
public class ArtifactAnalysisWorker {
    private static final Logger log=LoggerFactory.getLogger(ArtifactAnalysisWorker.class);
    private final AnalysisJobService jobs;
    private final DocumentationGenerator documentation;
    private final PdfReportGenerator pdfs;
    private final ThreadPoolTaskScheduler scheduler;

    public ArtifactAnalysisWorker(AnalysisJobService jobs,DocumentationGenerator documentation,
        PdfReportGenerator pdfs,@Qualifier("artifactWorkerScheduler") ThreadPoolTaskScheduler scheduler) {
        this.jobs=jobs;this.documentation=documentation;this.pdfs=pdfs;this.scheduler=scheduler;
        log.info("Documentation and export worker enabled");
    }

    @Scheduled(fixedDelayString="${app.analysis.artifact-poll-delay-ms:2000}",scheduler="artifactWorkerScheduler")
    public void poll() {
        try {jobs.claimNextArtifact().ifPresent(this::process);}
        catch(Exception e){log.warn("Artifact worker polling failed ({})",e.getClass().getSimpleName());}
    }
    private void process(Claim claim) {
        log.info("Artifact processing started: jobId={} type={}",claim.jobId(),claim.type());
        var lost=new AtomicBoolean();
        var heartbeat=scheduler.scheduleAtFixedRate(()->{
            try {jobs.renew(claim.jobId(),claim.token());}
            catch(Exception e){lost.set(true);log.warn("Artifact lease renewal failed: jobId={}",claim.jobId());}
        },Duration.ofSeconds(30));
        try {
            switch(claim.type()) {
                case DOCUMENTATION -> {
                    var docs=documentation.generate(claim);
                    heartbeat.cancel(false);
                    ensureLease(claim,lost);
                    jobs.completeDocumentation(claim.jobId(),claim.token(),docs);
                }
                case EXPORT -> {
                    var snapshot=jobs.exportSnapshot(claim.jobId(),claim.token());
                    byte[] pdf=pdfs.generate(snapshot);
                    heartbeat.cancel(false);
                    ensureLease(claim,lost);
                    jobs.completeExport(claim.jobId(),claim.token(),pdf);
                }
                default -> throw new IllegalArgumentException("Unexpected artifact type");
            }
            log.info("Artifact published: jobId={} type={}",claim.jobId(),claim.type());
        } catch(Exception | StackOverflowError e) {
            heartbeat.cancel(false);
            log.warn("Artifact processing failed: jobId={} type={} errorType={}",claim.jobId(),claim.type(),e.getClass().getSimpleName());
            if(!lost.get())try {jobs.fail(claim.jobId(),claim.token(),true);}
            catch(Exception ignored){log.warn("Artifact lease recovery will retry: jobId={}",claim.jobId());}
        } finally {heartbeat.cancel(false);}
    }
    private void ensureLease(Claim claim,AtomicBoolean lost) {
        if(lost.get()||Thread.currentThread().isInterrupted())throw new IllegalStateException("Lease lost or interrupted");
        jobs.renew(claim.jobId(),claim.token());
    }
}

package com.ai_powered_code_editor.service.impl;

import com.ai_powered_code_editor.cache.*;
import com.ai_powered_code_editor.dto.common.PageResponse;
import com.ai_powered_code_editor.dto.response.*;
import com.ai_powered_code_editor.dto.response.ReviewStatusResponse;
import com.ai_powered_code_editor.dto.response.ReportExportResponse;
import com.ai_powered_code_editor.entity.*;
import com.ai_powered_code_editor.enums.*;
import com.ai_powered_code_editor.repository.*;
import com.ai_powered_code_editor.service.AnalysisJobService;
import com.ai_powered_code_editor.service.support.*;
import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;
import static com.ai_powered_code_editor.service.support.ServiceSupport.*;

@Service
public class AnalysisJobServiceImpl implements AnalysisJobService {
    private static final Logger log=LoggerFactory.getLogger(AnalysisJobServiceImpl.class);
    private static final int MAX_ATTEMPTS=3;
    private static final Duration LEASE=Duration.ofMinutes(2);
    private final AnalysisJobRepository jobs;
    private final ReviewRepository reviews;
    private final ReviewFileRepository links;
    private final ReviewFindingRepository findings;
    private final ReviewMetricRepository metrics;
    private final DocumentationRepository docs;
    private final ReportExportRepository exports;
    private final ServiceCache cache;
    private final PrivateStorage storage;
    public AnalysisJobServiceImpl(AnalysisJobRepository jobs,ReviewRepository reviews,ReviewFileRepository links,
                                  ReviewFindingRepository findings,ReviewMetricRepository metrics,
                                  DocumentationRepository docs,ReportExportRepository exports,
                                  ServiceCache cache,PrivateStorage storage) {
        this.jobs=jobs;this.reviews=reviews;this.links=links;this.findings=findings;this.metrics=metrics;
        this.docs=docs;this.exports=exports;this.cache=cache;this.storage=storage;
    }

    @Override public AnalysisJobResponse get(UUID owner,UUID id) {
        return cache.read(owner,cache.key("job",id),CachePolicy.STATUS,new TypeReference<AnalysisJobResponse>() {},
                ()->job(jobs.findByIdAndReview_Project_User_Id(id,owner).orElseThrow(ServiceSupport::missing)));
    }
    @Override public PageResponse<AnalysisJobResponse> list(UUID owner,UUID id,int pn,int size) {
        if(pn<0||size<1||size>100) throw bad("Invalid paging");
        return cache.read(owner,cache.key("jobs",id,pn,size),CachePolicy.STATUS,new TypeReference<PageResponse<AnalysisJobResponse>>() {},()->{
            reviews.findByIdAndProject_User_Id(id,owner).orElseThrow(ServiceSupport::missing);
            return result(jobs.findByReview_IdAndReview_Project_User_Id(id,owner,page(pn,size)).map(ServiceSupport::job));
        });
    }
    private UUID owner(AnalysisJob j){return j.getReview().getProject().getUser().getId();}
    private ReportExport export(AnalysisJob j) {
        UUID id=UUID.fromString((String)j.getPayload().get("exportId"));
        ReportExport e=exports.findByIdAndReview_Project_User_Id(id,owner(j)).orElseThrow(ServiceSupport::missing);
        if(!e.getReview().getId().equals(j.getReview().getId())) throw conflict("Job/export mismatch");
        return e;
    }
    private List<ReviewFile> members(AnalysisJob j) {
        return links.findByReview_IdAndReview_Project_User_Id(j.getReview().getId(),owner(j),PageRequest.of(0,20)).getContent();
    }
    @Override @Transactional public Optional<Claim> claimNext() {
        return claim(jobs.lockClaimableJobs(Instant.now(),1));
    }
    @Override @Transactional public Optional<Claim> claimNextReview() {
        return claim(jobs.lockClaimableReviewJobs(Instant.now(),1));
    }
    @Override @Transactional public Optional<Claim> claimNextArtifact() {
        return claim(jobs.lockClaimableArtifactJobs(Instant.now(),1));
    }
    private Optional<Claim> claim(List<AnalysisJob> candidates) {
        if(candidates.isEmpty())return Optional.empty();
        AnalysisJob j=candidates.get(0);
        if(j.getAttempts()>=MAX_ATTEMPTS) {
            terminalFailure(j);sync(j);return Optional.empty();
        }
        j.setAttempts(j.getAttempts()+1);j.setStatus(JobStatus.RUNNING);
        j.setClaimToken(UUID.randomUUID());j.setLeaseUntil(Instant.now().plus(LEASE));j.setErrorMessage(null);
        if(j.getJobType()==JobType.REVIEW) j.getReview().setStatus(ReviewStatus.RUNNING);
        if(j.getJobType()==JobType.EXPORT) export(j).setStatus(ExportStatus.RUNNING);
        sync(j);
        var sources=members(j).stream().map(l->new SourceInput(l.getSourceFile().getId(),
                l.getSourceFile().getFileName(),l.getSourceFile().getStorageKey())).toList();
        log.debug("Analysis job claimed");
        return Optional.of(new Claim(j.getId(),j.getReview().getId(),j.getClaimToken(),j.getJobType(),j.getLeaseUntil(),
                j.getPayload()==null?Map.of():Map.copyOf(j.getPayload()),sources));
    }
    private AnalysisJob live(UUID id,UUID token,JobType type) {
        AnalysisJob j=jobs.lockLiveClaim(id,token,JobStatus.RUNNING,Instant.now())
                .orElseThrow(()->conflict("Claim expired or no longer owned"));
        if(j.getLeaseUntil()==null||!j.getLeaseUntil().isAfter(Instant.now()) ||
                (type!=null&&j.getJobType()!=type)) throw conflict("Claim expired or job type mismatch");
        return j;
    }
    @Override @Transactional public void renew(UUID id,UUID token) {
        live(id,token,null).setLeaseUntil(Instant.now().plus(LEASE));
    }
    private void sync(AnalysisJob j) {
        UUID ownerId=owner(j), jobId=j.getId(), reviewId=j.getReview().getId();
        cache.changed(ownerId);
        cache.warmAfterCommit(ownerId,cache.key("job",jobId),CachePolicy.STATUS,
                new TypeReference<AnalysisJobResponse>() {},()->job(jobs.findByIdAndReview_Project_User_Id(jobId,ownerId).orElseThrow(ServiceSupport::missing)));
        if(j.getJobType()==JobType.REVIEW)
            cache.warmAfterCommit(ownerId,cache.key("review-status",reviewId),CachePolicy.STATUS,
                    new TypeReference<ReviewStatusResponse>() {},()->ServiceSupport.status(reviews.findByIdAndProject_User_Id(reviewId,ownerId).orElseThrow(ServiceSupport::missing)));
        if(j.getJobType()==JobType.EXPORT) {
            UUID exportId=UUID.fromString((String)j.getPayload().get("exportId"));
            cache.warmAfterCommit(ownerId,cache.key("export",exportId),CachePolicy.STATUS,
                    new TypeReference<ReportExportResponse>() {},()->report(exports.findByIdAndReview_Project_User_Id(exportId,ownerId).orElseThrow(ServiceSupport::missing)));
        }
    }
    private void done(AnalysisJob j) {
        j.setStatus(JobStatus.COMPLETED);j.setLeaseUntil(null);j.setClaimToken(null);
        j.setErrorMessage(null);sync(j);log.info("Analysis job completed");
    }
    private static void len(String v,int max,boolean required) {
        if((required&&(v==null||v.isBlank()))||(v!=null&&v.length()>max)) throw bad("Invalid analyzer result field");
    }
    @Override @Transactional public void completeReview(UUID id,UUID token,ReviewResult q) {
        AnalysisJob j=live(id,token,JobType.REVIEW);
        Review r=j.getReview();
        if(q.status()!=ReviewStatus.COMPLETED && q.status()!=ReviewStatus.PARTIAL) throw bad("Invalid result status");
        if(q.score()!=null&&(q.score().signum()<0||q.score().compareTo(BigDecimal.valueOf(100))>0)) throw bad("Score outside range");
        len(q.summary(),40000,false);len(q.scoreVersion(),20,true);
        if(q.findings()==null||q.findings().size()>10000||q.metrics()==null||q.metrics().size()>21)
            throw bad("Invalid analyzer result size");
        Map<UUID,ReviewFile> selected=new HashMap<>();
        for(var f:members(j)) selected.put(f.getSourceFile().getId(),f);
        if(q.analyzedFiles()<0||q.analyzedFiles()>selected.size()) throw bad("Invalid coverage");
        Set<String> fingerprints=new HashSet<>();
        for(var x:q.findings()) {
            var link=selected.get(x.sourceFileId());
            if(link==null||x.source()==null||x.category()==null||x.severity()==null||
                    x.fingerprint()==null||!x.fingerprint().matches("[0-9a-f]{64}")||
                    !fingerprints.add(x.fingerprint())||(x.lineNumber()!=null&&x.lineNumber()<1))
                throw bad("Invalid finding membership or fields");
            len(x.toolName(),80,true);len(x.toolVersion(),50,false);len(x.ruleId(),100,false);
            len(x.issue(),10000,true);len(x.explanation(),30000,true);len(x.suggestion(),30000,true);
            ReviewFinding f=new ReviewFinding();f.setReviewFile(link);f.setSource(x.source());
            f.setToolName(x.toolName());f.setToolVersion(x.toolVersion());f.setRuleId(x.ruleId());
            f.setCategory(x.category());f.setSeverity(x.severity());f.setIssue(x.issue());
            f.setExplanation(x.explanation());f.setSuggestion(x.suggestion());f.setLineNumber(x.lineNumber());
            f.setFingerprint(x.fingerprint());findings.save(f);
        }
        Set<UUID> metricIds=new HashSet<>();
        for(var x:q.metrics()) {
            if((x.sourceFileId()!=null&&!selected.containsKey(x.sourceFileId()))||!metricIds.add(x.sourceFileId()))
                throw bad("Invalid metric membership");
            len(x.algorithmVersion(),30,true);
            for(Integer v:new Integer[]{x.totalLines(),x.classCount(),x.functionCount(),x.cyclomaticComplexity()})
                if(v!=null&&v<0)throw bad("Negative metric");
            if(x.maintainabilityIndex()!=null&&(x.maintainabilityIndex().signum()<0||x.maintainabilityIndex().compareTo(BigDecimal.valueOf(100))>0))
                throw bad("Invalid maintainability index");
            if(x.avgFunctionLength()!=null&&x.avgFunctionLength().signum()<0)throw bad("Invalid average function length");
            ReviewMetric m=new ReviewMetric();m.setReview(r);m.setSourceFileId(x.sourceFileId());
            m.setTotalLines(x.totalLines());m.setClassCount(x.classCount());m.setFunctionCount(x.functionCount());
            m.setCyclomaticComplexity(x.cyclomaticComplexity());m.setMaintainabilityIndex(x.maintainabilityIndex());
            m.setAvgFunctionLength(x.avgFunctionLength());m.setAlgorithmVersion(x.algorithmVersion());metrics.save(m);
        }
        if(q.staticStatus()==null||q.aiStatus()==null||!Set.of("COMPLETED","FAILED","PARTIAL","SKIPPED").contains(q.staticStatus())||
                !Set.of("COMPLETED","FAILED","PARTIAL","SKIPPED").contains(q.aiStatus())) throw bad("Invalid analyzer status");
        r.setCoverage(Map.of("totalFileCount",selected.size(),"analyzedFileCount",q.analyzedFiles(),
                "staticStatus",q.staticStatus(),"aiStatus",q.aiStatus()));
        r.setStatus(q.status());r.setReviewScore(q.score());r.setSummary(q.summary());
        r.setScoreVersion(q.scoreVersion());r.setCompletedAt(Instant.now());r.setErrorMessage(null);
        done(j);
    }
    @Override @Transactional public void completeDocumentation(UUID id,UUID token,Map<DocumentationType,String> result) {
        AnalysisJob j=live(id,token,JobType.DOCUMENTATION);
        Object requested=j.getPayload().get("docTypes");
        if(!(requested instanceof Collection<?> expected)||result==null||result.isEmpty()||
                !new HashSet<>(expected).equals(new HashSet<>(result.keySet().stream().map(Enum::name).toList())))
            throw bad("Documentation types differ from job");
        for(var e:result.entrySet()){
            len(e.getValue(),500000,true); Documentation d=new Documentation();
            d.setReview(j.getReview());d.setDocType(e.getKey());d.setContent(e.getValue());docs.save(d);
        }
        done(j);
    }
    @Override @Transactional public ExportSnapshot exportSnapshot(UUID id,UUID token) {
        AnalysisJob j=live(id,token,JobType.EXPORT);
        export(j); // validates that the export belongs to this review
        Review r=j.getReview();
        UUID owner=owner(j),rid=r.getId();
        var aggregate=metrics.findByReview_IdAndReview_Project_User_IdAndSourceFileIdIsNull(rid,owner)
                .map(ServiceSupport::metric).orElse(null);
        var perFile=metrics.findByReview_IdAndReview_Project_User_IdAndSourceFileIdIsNotNull(
                rid,owner,PageRequest.of(0,20,Sort.by("id"))).map(ServiceSupport::metric).getContent();
        // Caps protect heap; the report explicitly labels omitted findings.
        var page=findings.findByReviewFile_Review_IdAndReviewFile_Review_Project_User_Id(
                rid,owner,PageRequest.of(0,250,Sort.by("id")));
        var latest=new ArrayList<DocumentationResponse>();
        for(DocumentationType type:DocumentationType.values()) {
            docs.findByReview_IdAndReview_Project_User_IdAndDocType(rid,owner,type,
                    PageRequest.of(0,1,Sort.by(Sort.Order.desc("createdAt"),Sort.Order.desc("id"))))
                    .stream().findFirst().map(ServiceSupport::doc).ifPresent(latest::add);
        }
        var sources=members(j).stream().map(l->new SourceInput(l.getSourceFile().getId(),
                l.getSourceFile().getFileName(),l.getSourceFile().getStorageKey())).toList();
        return new ExportSnapshot(r.getProject().getProjectName(),ServiceSupport.review(r),aggregate,
                List.copyOf(perFile),page.map(ServiceSupport::finding).getContent(),page.getTotalElements(),
                List.copyOf(latest),sources);
    }
    @Override @Transactional public void completeExport(UUID id,UUID token,byte[] pdf) {
        AnalysisJob j=live(id,token,JobType.EXPORT);
        if(pdf==null||pdf.length<5||pdf.length>50*1024*1024||
                !new String(pdf,0,5,java.nio.charset.StandardCharsets.US_ASCII).equals("%PDF-")) throw bad("Invalid generated PDF");
        ReportExport e=export(j); e.setStorageKey(storage.write(pdf)); e.setStatus(ExportStatus.COMPLETED);
        done(j);
    }
    private void terminalFailure(AnalysisJob j){
        j.setStatus(JobStatus.FAILED);j.setErrorMessage("PROCESSING_FAILED");j.setClaimToken(null);j.setLeaseUntil(null);
        if(j.getJobType()==JobType.REVIEW){
            j.getReview().setStatus(ReviewStatus.FAILED);j.getReview().setCompletedAt(Instant.now());
            j.getReview().setErrorMessage("ANALYSIS_FAILED");
        }
        if(j.getJobType()==JobType.EXPORT)export(j).setStatus(ExportStatus.FAILED);
    }
    @Override @Transactional public void fail(UUID id,UUID token,boolean retryable){
        AnalysisJob j=live(id,token,null);
        if(retryable&&j.getAttempts()<MAX_ATTEMPTS){
            j.setStatus(JobStatus.QUEUED);j.setAvailableAt(Instant.now().plusSeconds(30L*j.getAttempts()));
            j.setClaimToken(null);j.setLeaseUntil(null);j.setErrorMessage("RETRY_PENDING");
            if(j.getJobType()==JobType.REVIEW)j.getReview().setStatus(ReviewStatus.QUEUED);
            if(j.getJobType()==JobType.EXPORT)export(j).setStatus(ExportStatus.QUEUED);
        }else terminalFailure(j);
        sync(j);log.warn("Analysis job failed or scheduled for retry");
    }
}

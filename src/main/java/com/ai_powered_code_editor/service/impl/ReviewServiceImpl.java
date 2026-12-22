package com.ai_powered_code_editor.service.impl;

import com.ai_powered_code_editor.dto.request.*;
import com.ai_powered_code_editor.dto.response.*;
import com.ai_powered_code_editor.dto.common.PageResponse;
import java.util.*;
import com.ai_powered_code_editor.cache.*;
import com.ai_powered_code_editor.entity.*;
import com.ai_powered_code_editor.enums.*;
import com.ai_powered_code_editor.repository.*;
import com.ai_powered_code_editor.service.*;
import com.ai_powered_code_editor.service.support.*;
import com.ai_powered_code_editor.util.Validation;
import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import java.time.*;
import static com.ai_powered_code_editor.service.support.ServiceSupport.*;

@Service
public class ReviewServiceImpl implements ReviewService {
    private final ProjectRepository projects;
    private final ReviewRepository reviews;
    private final SourceFileRepository files;
    private final ReviewFileRepository links;
    private final AnalysisJobRepository jobs;
    private final Validation validation;
    private final ServiceCache cache;
    public ReviewServiceImpl(ProjectRepository projects, ReviewRepository reviews, SourceFileRepository files, ReviewFileRepository links, AnalysisJobRepository jobs, Validation validation, ServiceCache cache) { this.projects = projects; this.reviews = reviews; this.files = files; this.links = links; this.jobs = jobs; this.validation = validation; this.cache = cache; }
    @Override @Transactional
    public ReviewAcceptedResponse create(UUID owner,UUID projectId,String key,CreateReviewRequest q) {
        validation.validateCreateReview(q); validation.validateIdempotencyKey(key);
        Project p=projects.lockOwnedProject(projectId,owner).orElseThrow(ServiceSupport::missing);
        var existing=reviews.findByProject_IdAndProject_User_IdAndIdempotencyKey(projectId,owner,key);
        if(existing.isPresent()) {
            Review r=existing.get();
            var prior=links.findByReview_IdAndReview_Project_User_Id(r.getId(),owner,PageRequest.of(0,20));
            Set<UUID> priorIds=new HashSet<>();
            prior.forEach(f -> priorIds.add(f.getSourceFile().getId()));
            if(!priorIds.equals(new HashSet<>(q.sourceFileIds()))) throw conflict("Idempotency key used for another request");
            // Compare original AI option retained in the job payload, not mutable review coverage.
            var reviewJob=jobs.findFirstByReview_IdAndJobTypeOrderByCreatedAtAsc(r.getId(),JobType.REVIEW)
                    .orElseThrow(() -> conflict("Original review job is unavailable"));
            if(!Objects.equals(reviewJob.getPayload().get("aiEnabled"),q.aiEnabled())) throw conflict("Idempotency key used for another request");
            return accepted(r);
        }
        var selected=files.findByIdInAndProject_IdAndProject_User_Id(q.sourceFileIds(),projectId,owner);
        if(selected.size()!=q.sourceFileIds().size()) throw bad("One or more source files are unavailable");
        Review r=new Review();r.setProject(p);r.setIdempotencyKey(key);r.setStatus(ReviewStatus.QUEUED);
        reviews.saveAndFlush(r);
        for(var f:selected) links.save(new ReviewFile(r,f));
        AnalysisJob job=new AnalysisJob();job.setReview(r);job.setJobType(JobType.REVIEW);
        job.setPayload(Map.of("aiEnabled",q.aiEnabled()));jobs.save(job);
        UUID reviewId=r.getId();
        cache.changed(owner); cache.warmAfterCommit(owner,cache.key("review-status",reviewId),CachePolicy.STATUS,
                new TypeReference<ReviewStatusResponse>() {},() -> loadStatus(owner,reviewId));
        return accepted(r);
    }
    private ReviewAcceptedResponse accepted(Review r) {
        return new ReviewAcceptedResponse(r.getId(),r.getStatus(),"/api/v1/reviews/"+r.getId()+"/status");
    }
    private Review owned(UUID owner,UUID id) { return reviews.findByIdAndProject_User_Id(id,owner).orElseThrow(ServiceSupport::missing); }
    private ReviewStatusResponse loadStatus(UUID owner,UUID id) { return ServiceSupport.status(owned(owner,id)); }
    @Override public ReviewStatusResponse status(UUID owner,UUID id) {
        return cache.read(owner,cache.key("review-status",id),CachePolicy.STATUS,new TypeReference<ReviewStatusResponse>() {},
                () -> loadStatus(owner,id));
    }
    @Override public ReviewDetailResponse get(UUID owner,UUID id) {
        return cache.read(owner,cache.key("review",id),CachePolicy.RESULTS,new TypeReference<ReviewDetailResponse>() {},() -> {
            Review r=owned(owner,id);
            var f=links.findByReview_IdAndReview_Project_User_Id(id,owner,PageRequest.of(0,20,Sort.by("id.sourceFileId"))).map(ServiceSupport::link).getContent();
            // Only allowlisted fields from JSONB; worker may supply typed coverage in a later extension.
            var c=r.getCoverage();
            ReviewCoverageResponse coverage=c==null?null:new ReviewCoverageResponse(
                    number(c.get("totalFileCount")),number(c.get("analyzedFileCount")),
                    statusText(c.get("staticStatus")),statusText(c.get("aiStatus")),List.of());
            return new ReviewDetailResponse(id,r.getProject().getId(),r.getStatus(),r.getReviewScore(),r.getSummary(),r.getScoreVersion(),
                    coverage,f,r.getStatus()==ReviewStatus.FAILED?"ANALYSIS_FAILED":null,r.getCreatedAt(),r.getCompletedAt());
        });
    }
    private Integer number(Object x){return x instanceof Number n?n.intValue():null;}
    private String statusText(Object x){return x instanceof String s && Set.of("COMPLETED","FAILED","PARTIAL","SKIPPED","QUEUED","RUNNING").contains(s)?s:null;}
    @Override public PageResponse<ReviewSummaryResponse> list(UUID owner,ReviewSearchRequest q) {
        validation.validateReviewSearch(q);var pg=page(q.page(),q.size());
        return cache.read(owner,cache.key("reviews",q),CachePolicy.STANDARD,new TypeReference<PageResponse<ReviewSummaryResponse>>() {},() -> {
            Specification<Review> spec=(r,c,b)->b.equal(r.get("project").get("user").get("id"),owner);
            if(q.projectId()!=null) spec=spec.and((r,c,b)->b.equal(r.get("project").get("id"),q.projectId()));
            if(q.status()!=null) spec=spec.and((r,c,b)->b.equal(r.get("status"),q.status()));
            if(q.language()!=null) spec=spec.and((r,c,b)->b.equal(r.get("project").get("language"),q.language()));
            if(q.search()!=null&&!q.search().isBlank()) spec=spec.and((r,c,b)->b.gt(b.locate(b.lower(r.get("summary")),q.search().toLowerCase(Locale.ROOT)),0));
            return result(reviews.findAll(spec,pg).map(ServiceSupport::review));
        });
    }
}

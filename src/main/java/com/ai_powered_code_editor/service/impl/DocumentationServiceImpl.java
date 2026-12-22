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
public class DocumentationServiceImpl implements DocumentationService {
    private final ReviewRepository reviews;
    private final DocumentationRepository docs;
    private final AnalysisJobRepository jobs;
    private final Validation validation;
    private final ServiceCache cache;
    public DocumentationServiceImpl(ReviewRepository reviews, DocumentationRepository docs, AnalysisJobRepository jobs, Validation validation, ServiceCache cache) { this.reviews = reviews; this.docs = docs; this.jobs = jobs; this.validation = validation; this.cache = cache; }
    @Override @Transactional public AnalysisJobResponse generate(UUID owner,UUID id,GenerateDocumentationRequest q) {
        validation.validateGenerateDocumentation(q);
        Review r=reviews.lockOwnedReview(id,owner).orElseThrow(ServiceSupport::missing);
        if(r.getStatus()!=ReviewStatus.COMPLETED && r.getStatus()!=ReviewStatus.PARTIAL) throw conflict("Review is not ready");
        if(jobs.existsByReview_IdAndJobTypeAndStatusIn(id,JobType.DOCUMENTATION,List.of(JobStatus.QUEUED,JobStatus.RUNNING)))
            throw conflict("Documentation generation is already pending");
        AnalysisJob j=new AnalysisJob();j.setReview(r);j.setJobType(JobType.DOCUMENTATION);
        j.setPayload(Map.of("docTypes",q.docTypes().stream().map(Enum::name).sorted().toList()));
        jobs.saveAndFlush(j);cache.changed(owner);
        UUID jobId=j.getId();
        cache.warmAfterCommit(owner,cache.key("job",jobId),CachePolicy.STATUS,new TypeReference<AnalysisJobResponse>() {},
                ()->job(jobs.findByIdAndReview_Project_User_Id(jobId,owner).orElseThrow(ServiceSupport::missing)));
        return job(j);
    }
    @Override public DocumentationResponse get(UUID owner,UUID id) {
        return cache.read(owner,cache.key("doc",id),CachePolicy.RESULTS,new TypeReference<DocumentationResponse>() {},
                ()->doc(docs.findByIdAndReview_Project_User_Id(id,owner).orElseThrow(ServiceSupport::missing)));
    }
    @Override public PageResponse<DocumentationResponse> list(UUID owner,UUID id,int pn,int size) {
        if(pn<0||size<1||size>100) throw bad("Invalid paging");
        return cache.read(owner,cache.key("docs",id,pn,size),CachePolicy.RESULTS,new TypeReference<PageResponse<DocumentationResponse>>() {},()->{
            reviews.findByIdAndProject_User_Id(id,owner).orElseThrow(ServiceSupport::missing);
            return result(docs.findByReview_IdAndReview_Project_User_Id(id,owner,page(pn,size)).map(ServiceSupport::doc));
        });
    }
}

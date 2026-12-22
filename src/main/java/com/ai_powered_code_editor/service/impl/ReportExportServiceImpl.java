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
public class ReportExportServiceImpl implements ReportExportService {
    private final ReviewRepository reviews;
    private final ReportExportRepository exports;
    private final AnalysisJobRepository jobs;
    private final Validation validation;
    private final ServiceCache cache;
    private final PrivateStorage storage;
    public ReportExportServiceImpl(ReviewRepository reviews, ReportExportRepository exports, AnalysisJobRepository jobs, Validation validation, ServiceCache cache, PrivateStorage storage) { this.reviews = reviews; this.exports = exports; this.jobs = jobs; this.validation = validation; this.cache = cache; this.storage = storage; }
    @Override @Transactional public ReportExportResponse create(UUID owner,UUID id,CreateReportExportRequest q) {
        validation.validateCreateReportExport(q);
        Review r=reviews.lockOwnedReview(id,owner).orElseThrow(ServiceSupport::missing);
        if(r.getStatus()!=ReviewStatus.COMPLETED && r.getStatus()!=ReviewStatus.PARTIAL) throw conflict("Review is not ready");
        if(q.format()!=ReportFormat.PDF) throw bad("Only PDF exports are enabled");
        if(jobs.existsByReview_IdAndJobTypeAndStatusIn(id,JobType.EXPORT,List.of(JobStatus.QUEUED,JobStatus.RUNNING)))
            throw conflict("Export is already pending");
        ReportExport e=new ReportExport();e.setReview(r);e.setFormat(q.format());exports.saveAndFlush(e);
        AnalysisJob j=new AnalysisJob();j.setReview(r);j.setJobType(JobType.EXPORT);j.setPayload(Map.of("exportId",e.getId().toString()));
        jobs.save(j);cache.changed(owner);
        UUID exportId=e.getId();
        cache.warmAfterCommit(owner,cache.key("export",exportId),CachePolicy.STATUS,new TypeReference<ReportExportResponse>() {},
                ()->report(exports.findByIdAndReview_Project_User_Id(exportId,owner).orElseThrow(ServiceSupport::missing)));
        return report(e);
    }
    @Override public ReportExportResponse get(UUID owner,UUID id) {
        return cache.read(owner,cache.key("export",id),CachePolicy.STATUS,new TypeReference<ReportExportResponse>() {},
                ()->report(exports.findByIdAndReview_Project_User_Id(id,owner).orElseThrow(ServiceSupport::missing)));
    }
    @Override public PageResponse<ReportExportResponse> list(UUID owner,UUID id,int pn,int size) {
        if(pn<0||size<1||size>100) throw bad("Invalid paging");
        return cache.read(owner,cache.key("exports",id,pn,size),CachePolicy.STATUS,new TypeReference<PageResponse<ReportExportResponse>>() {},()->{
            reviews.findByIdAndProject_User_Id(id,owner).orElseThrow(ServiceSupport::missing);
            return result(exports.findByReview_IdAndReview_Project_User_Id(id,owner,page(pn,size)).map(ServiceSupport::report));
        });
    }
    // Never cache report bytes or authorize downloads from cached metadata.
    @Override @Transactional(readOnly=true) public byte[] download(UUID owner,UUID id) {
        ReportExport e=exports.findByIdAndReview_Project_User_IdAndStatus(id,owner,ExportStatus.COMPLETED).orElseThrow(ServiceSupport::missing);
        return storage.read(e.getStorageKey());
    }
}

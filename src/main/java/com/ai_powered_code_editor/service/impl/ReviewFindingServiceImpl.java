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
public class ReviewFindingServiceImpl implements ReviewFindingService {
    private final ReviewRepository reviews;
    private final ReviewFindingRepository findings;
    private final Validation validation;
    private final ServiceCache cache;
    public ReviewFindingServiceImpl(ReviewRepository reviews, ReviewFindingRepository findings, Validation validation, ServiceCache cache) { this.reviews = reviews; this.findings = findings; this.validation = validation; this.cache = cache; }
    @Override public ReviewFindingResponse get(UUID owner,UUID id) {
        return cache.read(owner,cache.key("finding",id),CachePolicy.RESULTS,new TypeReference<ReviewFindingResponse>() {},
                ()->finding(findings.findByIdAndReviewFile_Review_Project_User_Id(id,owner).orElseThrow(ServiceSupport::missing)));
    }
    @Override public PageResponse<ReviewFindingResponse> list(UUID owner,UUID reviewId,FindingSearchRequest q) {
        validation.validateFindingSearch(q);
        return cache.read(owner,cache.key("findings",reviewId,q),CachePolicy.RESULTS,new TypeReference<PageResponse<ReviewFindingResponse>>() {},()->{
            reviews.findByIdAndProject_User_Id(reviewId,owner).orElseThrow(ServiceSupport::missing);
            Specification<ReviewFinding> spec=(r,c,b)->b.and(
                    b.equal(r.get("reviewFile").get("review").get("id"),reviewId),
                    b.equal(r.get("reviewFile").get("review").get("project").get("user").get("id"),owner));
            if(q.severity()!=null) spec=spec.and((r,c,b)->b.equal(r.get("severity"),q.severity()));
            if(q.category()!=null) spec=spec.and((r,c,b)->b.equal(r.get("category"),q.category()));
            if(q.source()!=null) spec=spec.and((r,c,b)->b.equal(r.get("source"),q.source()));
            return result(findings.findAll(spec,page(q.page(),q.size())).map(ServiceSupport::finding));
        });
    }
}

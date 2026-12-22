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
public class ReviewMetricServiceImpl implements ReviewMetricService {
    private final ReviewRepository reviews;
    private final ReviewMetricRepository metrics;
    private final ServiceCache cache;
    public ReviewMetricServiceImpl(ReviewRepository reviews, ReviewMetricRepository metrics, ServiceCache cache) { this.reviews = reviews; this.metrics = metrics; this.cache = cache; }
    @Override public ReviewMetricsResponse get(UUID owner,UUID id) {
        return cache.read(owner,cache.key("metrics",id),CachePolicy.RESULTS,new TypeReference<ReviewMetricsResponse>() {},()->{
            reviews.findByIdAndProject_User_Id(id,owner).orElseThrow(ServiceSupport::missing);
            var aggregate=metrics.findByReview_IdAndReview_Project_User_IdAndSourceFileIdIsNull(id,owner).map(ServiceSupport::metric).orElse(null);
            var items=metrics.findByReview_IdAndReview_Project_User_IdAndSourceFileIdIsNotNull(id,owner,PageRequest.of(0,20,Sort.by("sourceFileId"))).map(ServiceSupport::metric).getContent();
            return new ReviewMetricsResponse(id,aggregate,items);
        });
    }
}

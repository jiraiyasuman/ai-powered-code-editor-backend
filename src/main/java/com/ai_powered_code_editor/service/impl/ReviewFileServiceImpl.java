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
public class ReviewFileServiceImpl implements ReviewFileService {
    private final ReviewRepository reviews;
    private final ReviewFileRepository links;
    private final ServiceCache cache;
    public ReviewFileServiceImpl(ReviewRepository reviews, ReviewFileRepository links, ServiceCache cache) { this.reviews = reviews; this.links = links; this.cache = cache; }
    @Override public PageResponse<ReviewFileResponse> list(UUID owner,UUID reviewId,int pn,int size) {
        if(pn<0||size<1||size>100) throw bad("Invalid paging");
        return cache.read(owner,cache.key("review-files",reviewId,pn,size),CachePolicy.RESULTS,
                new TypeReference<PageResponse<ReviewFileResponse>>() {},() -> {
            reviews.findByIdAndProject_User_Id(reviewId,owner).orElseThrow(ServiceSupport::missing);
            return result(links.findByReview_IdAndReview_Project_User_Id(reviewId,owner,linkPage(pn,size)).map(ServiceSupport::link));
        });
    }
}

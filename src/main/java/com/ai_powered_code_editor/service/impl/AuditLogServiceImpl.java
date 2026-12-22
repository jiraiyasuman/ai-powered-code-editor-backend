package com.ai_powered_code_editor.service.impl;

import com.ai_powered_code_editor.cache.*;

import com.ai_powered_code_editor.dto.common.PageResponse;
import com.ai_powered_code_editor.entity.AuditLog;
import com.ai_powered_code_editor.enums.CachePolicy;
import com.ai_powered_code_editor.repository.*;
import com.ai_powered_code_editor.service.AuditLogService;
import com.ai_powered_code_editor.service.support.ServiceSupport;
import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;
import static com.ai_powered_code_editor.service.support.ServiceSupport.*;

@Service
public class AuditLogServiceImpl implements AuditLogService {
    private final UserRepository users;private final AuditLogRepository logs;private final ServiceCache cache;
    public AuditLogServiceImpl(UserRepository users,AuditLogRepository logs,ServiceCache cache){
        this.users=users;this.logs=logs;this.cache=cache;
    }
    // Internal only. Do not accept arbitrary event descriptions, source code or credentials.
    @Override @Transactional public void record(UUID owner,String action,String entityType,UUID entityId){
        if(action==null||!action.matches("[A-Z0-9_]{1,100}")||entityType==null||!entityType.matches("[A-Z0-9_]{1,50}"))throw bad("Invalid audit code");
        AuditLog a=new AuditLog();a.setUser(users.findById(owner).orElseThrow(ServiceSupport::missing));
        a.setAction(action);a.setEntityType(entityType);a.setEntityId(entityId);logs.save(a);cache.changed(owner);
    }
    @Override public PageResponse<AuditEntry> list(UUID owner,int pn,int size){
        if(pn<0||size<1||size>100)throw bad("Invalid paging");
        return cache.read(owner,cache.key("audit",pn,size),CachePolicy.STANDARD,
                new TypeReference<PageResponse<AuditEntry>>() {},()->result(logs.findByUser_Id(owner,page(pn,size))
                        .map(a->new AuditEntry(a.getId(),a.getAction(),a.getEntityType(),a.getEntityId(),a.getCreatedAt()))));
    }
}

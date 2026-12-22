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
public class SourceFileServiceImpl implements SourceFileService {
    private final ProjectRepository projects;
    private final SourceFileRepository files;
    private final ReviewFileRepository links;
    private final Validation validation;
    private final ServiceCache cache;
    private final PrivateStorage storage;
    public SourceFileServiceImpl(ProjectRepository projects, SourceFileRepository files, ReviewFileRepository links, Validation validation, ServiceCache cache, PrivateStorage storage) { this.projects = projects; this.files = files; this.links = links; this.validation = validation; this.cache = cache; this.storage = storage; }
    private SourceFileResponse persist(Project p, String name, byte[] bytes) {
        if(bytes.length == 0 || bytes.length > 1048576) throw bad("Invalid source size");
        try {
            String text = java.nio.charset.StandardCharsets.UTF_8.newDecoder()
                    .decode(java.nio.ByteBuffer.wrap(bytes)).toString();
            if(text.isBlank() || text.indexOf(0)>=0) throw bad("Source must be nonblank UTF-8 text");
        } catch(java.nio.charset.CharacterCodingException ex) { throw bad("Source must be UTF-8"); }
        SourceFile f = new SourceFile();
        f.setProject(p); f.setFileName(name); f.setRelativePath(name); f.setLanguage(p.getLanguage());
        f.setFileSize(bytes.length);
        try { f.setFileHash(java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes))); }
        catch(java.security.NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
        f.setStorageKey(storage.write(bytes)); files.saveAndFlush(f);
        return file(f);
    }
    @Override @Transactional
    public FileUploadResponse upload(UUID owner, UUID id, FileUploadRequest q) {
        Project p=projects.lockOwnedProject(id,owner).orElseThrow(ServiceSupport::missing);
        if(p.getUploadType()!=UploadType.FILE) throw conflict("Project is not a file upload project");
        validation.validateFileUpload(q,p.getLanguage());
        List<SourceFileResponse> result=new ArrayList<>();
        long total=0;
        for(var upload:q.files()) {
            try(var stream=upload.getInputStream()) {
                byte[] bytes=stream.readNBytes(1048577);
                total+=bytes.length;
                if(total>5L*1048576) throw bad("Upload exceeds 5 MiB");
                result.add(persist(p,upload.getOriginalFilename(),bytes));
            } catch(java.io.IOException ex) { throw bad("Cannot read source file"); }
        }
        cache.changed(owner);
        for(var f:result) warm(owner,id,f.id());
        return new FileUploadResponse(id,List.copyOf(result));
    }
    @Override @Transactional
    public SourceFileResponse createSnippet(UUID owner, UUID id, CodeSnippetRequest q) {
        validation.validateCodeSnippet(q);
        Project p=projects.lockOwnedProject(id,owner).orElseThrow(ServiceSupport::missing);
        if(p.getUploadType()!=UploadType.SNIPPET || p.getLanguage()!=q.language()) throw conflict("Project language or upload mode mismatch");
        var f=persist(p,q.fileName(),q.code().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        cache.changed(owner); warm(owner,id,f.id()); return f;
    }
    private SourceFileResponse load(UUID owner,UUID projectId,UUID id) {
        return file(files.findByIdAndProject_IdAndProject_User_Id(id,projectId,owner).orElseThrow(ServiceSupport::missing));
    }
    private void warm(UUID owner,UUID projectId,UUID id) {
        cache.warmAfterCommit(owner,cache.key("file",projectId,id),CachePolicy.STANDARD,new TypeReference<SourceFileResponse>() {},
                () -> load(owner,projectId,id));
    }
    @Override public SourceFileResponse get(UUID owner,UUID projectId,UUID id) {
        return cache.read(owner,cache.key("file",projectId,id),CachePolicy.STANDARD,new TypeReference<SourceFileResponse>() {},
                () -> load(owner,projectId,id));
    }
    @Override public PageResponse<SourceFileResponse> list(UUID owner,UUID projectId,int pn,int size) {
        checkPage(pn,size);
        return cache.read(owner,cache.key("files",projectId,pn,size),CachePolicy.STANDARD,
                new TypeReference<PageResponse<SourceFileResponse>>() {},() -> {
                    projects.findByIdAndUser_Id(projectId,owner).orElseThrow(ServiceSupport::missing);
                    return result(files.findByProject_IdAndProject_User_Id(projectId,owner,page(pn,size)).map(ServiceSupport::file));
                });
    }
    @Override @Transactional public void delete(UUID owner,UUID projectId,UUID id) {
        projects.lockOwnedProject(projectId,owner).orElseThrow(ServiceSupport::missing);
        SourceFile f=files.findByIdAndProject_IdAndProject_User_Id(id,projectId,owner).orElseThrow(ServiceSupport::missing);
        if(links.existsBySourceFile_IdAndSourceFile_Project_User_Id(id,owner)) throw conflict("Reviewed source snapshots cannot be deleted");
        files.delete(f); cache.changed(owner); storage.deleteAfterCommit(f.getStorageKey());
    }
    private void checkPage(int pn,int size) {
        if(pn<0 || size<1 || size>100) throw bad("Invalid paging");
    }
}

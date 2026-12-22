package com.ai_powered_code_editor.controller;

import com.ai_powered_code_editor.dto.request.ProjectSearchRequest;
import com.ai_powered_code_editor.util.Validation;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;
import java.util.UUID;

final class ControllerSupport {
    private ControllerSupport() {}
    static UUID owner(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null) throw unauthorized();
        try {
            UUID id = UUID.fromString(jwt.getSubject());
            if (!id.toString().equalsIgnoreCase(jwt.getSubject())) throw unauthorized();
            return id;
        } catch (IllegalArgumentException ex) { throw unauthorized(); }
    }
    private static ResponseStatusException unauthorized() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid authentication");
    }
    static void paging(Validation validation, int page, int size) {
        // Reuse exact Jakarta paging constraints from the uploaded Validation class.
        validation.validateProjectSearch(new ProjectSearchRequest(null,page,size));
    }
    static <T> ResponseEntity<T> ok(T data) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(data);
    }
    static <T> ResponseEntity<T> created(T data) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(data);
    }
    static <T> ResponseEntity<T> accepted(T data) {
        return ResponseEntity.accepted().cacheControl(CacheControl.noStore()).body(data);
    }
    static ResponseEntity<Void> noContent() {
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
}

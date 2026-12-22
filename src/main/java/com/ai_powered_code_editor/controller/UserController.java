package com.ai_powered_code_editor.controller;

import com.ai_powered_code_editor.dto.request.*;
import com.ai_powered_code_editor.dto.response.*;
import com.ai_powered_code_editor.dto.common.PageResponse;
import com.ai_powered_code_editor.service.*;
import com.ai_powered_code_editor.util.Validation;
import com.ai_powered_code_editor.enums.*;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;
import static com.ai_powered_code_editor.controller.ControllerSupport.*;

@RestController
@RequestMapping("/api/v1/users/me")
@PreAuthorize("hasRole('USER')")
public class UserController {
    private final UserService users;
    private final Validation validation;
    private final AuthCookies cookies;

    public UserController(UserService users, Validation validation, AuthCookies cookies) {
        this.users=users; this.validation=validation; this.cookies=cookies;
    }

    @GetMapping
    public ResponseEntity<UserResponse> me(@AuthenticationPrincipal Jwt jwt) {
        return ok(users.getProfile(owner(jwt)));
    }

    @PatchMapping(consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<UserResponse> update(@AuthenticationPrincipal Jwt jwt,
            @RequestBody UpdateProfileRequest request) {
        UUID id=owner(jwt);
        validation.validateUpdateProfile(request);
        return ok(users.updateProfile(id,request));
    }

    @PatchMapping(value="/password",consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal Jwt jwt,
            @RequestBody ChangePasswordRequest request) {
        UUID id=owner(jwt);
        validation.validateChangePassword(request);
        users.changePassword(id,request);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE,cookies.clear().toString()).build();
    }

}

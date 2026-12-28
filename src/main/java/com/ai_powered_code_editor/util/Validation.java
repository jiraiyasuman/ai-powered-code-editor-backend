package com.ai_powered_code_editor.util;

import com.ai_powered_code_editor.dto.request.*;
import com.ai_powered_code_editor.enums.ProgrammingLanguage;
import com.ai_powered_code_editor.exception.FormValidationException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static com.ai_powered_code_editor.util.Constants.*;

@Component
public class Validation {

    private static final Logger log = LoggerFactory.getLogger(Validation.class);
    private final Validator validator;

    public Validation(Validator validator) {
        this.validator = validator;
    }

    // Bean Validation reads the annotations already present on every request DTO.
    // The map belongs to the current call, never to the singleton Spring bean.
    private Map<String, String> check(Object request) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (request == null) {
            reject(errors, "request", "Request body must not be null");
            finish("request", errors);
            return errors; // finish always throws for this case
        }
        List<ConstraintViolation<Object>> violations =
                new ArrayList<>(validator.validate(request));
        violations.sort(Comparator.comparing(
                (ConstraintViolation<Object> v) -> v.getPropertyPath().toString())
                .thenComparing(ConstraintViolation::getMessage));
        for (ConstraintViolation<Object> v : violations) {
            reject(errors, v.getPropertyPath().toString(), v.getMessage());
        }
        return errors;
    }

    private void reject(Map<String, String> errors, String field, String message) {
        errors.putIfAbsent(field, message);
    }

    private void finish(String form, Map<String, String> errors) {
        if (!errors.isEmpty()) {
            log.debug("Validation rejected: form={}, invalidFieldCount={}", form, errors.size());
            throw new FormValidationException(errors);
        }
        log.debug("Validation passed: form={}", form);
    }

    private void password(Map<String, String> errors, String field, String value) {
        if (value == null || value.isBlank()) {
            reject(errors, field, "Password is required");
        } else if (value.length() > MAX_PASSWORD_BYTES ||
                value.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            reject(errors, field, "Password must not exceed 72 UTF-8 bytes");
        } else if (value.indexOf('\0') >= 0) {
            reject(errors, field, "Password must not contain NUL characters");
        }
    }

    private void newPassword(Map<String, String> errors, String field, String value) {
        password(errors, field, value);
        // Existing DTOs specify 8-72 characters. No new composition rule is imposed.
        if (value != null && value.length() < MIN_NEW_PASSWORD_LENGTH) {
            reject(errors, field, "Password must contain at least 8 characters");
        }
    }

    private void text(Map<String, String> errors, String field, String value) {
        if (value != null && (value.isBlank() || value.codePoints().anyMatch(Character::isISOControl))) {
            reject(errors, field, "Value must not be blank or contain control characters");
        }
    }

    private void personalName(Map<String, String> errors, String value, boolean required) {
        if (value == null && !required) return;
        if (value == null || value.isBlank()) {
            reject(errors, "name", "Full name is required");
        } else if (value.length() > 100) {
            reject(errors, "name", "Name must not exceed 100 characters");
        } else if (!value.matches("[A-Za-z]+(?: +[A-Za-z]+)*")) {
            reject(errors, "name", "Name must contain only letters (A-Z, a-z) and spaces between words");
        }
    }

    // 1. Registration (single USER role; no role submitted by the client)
    public void validateRegistration(UserRegistrationRequest request) {
        var errors = check(request);
        personalName(errors, request.name(), true);
        newPassword(errors, "password", request.password());
        finish("registration", errors);
    }

    // 2. Login: never enforce a new-password strength rule on existing credentials.
    public void validateLogin(UserLoginRequest request) {
        var errors = check(request);
        password(errors, "password", request.password());
        finish("login", errors);
    }

    // 3. Forgot password: never query account existence in the validator.
    public void validateForgotPassword(ForgotPasswordRequest request) {
        finish("forgotPassword", check(request));
    }

    // 4. Reset password
    public void validateResetPassword(ResetPasswordRequest request) {
        var errors = check(request);
        text(errors, "token", request.token());
        newPassword(errors, "newPassword", request.newPassword());
        finish("resetPassword", errors);
    }

    // 5. Change password
    public void validateChangePassword(ChangePasswordRequest request) {
        var errors = check(request);
        password(errors, "currentPassword", request.currentPassword());
        newPassword(errors, "newPassword", request.newPassword());
        if (request.currentPassword() != null &&
                request.currentPassword().equals(request.newPassword())) {
            reject(errors, "newPassword", "New password must differ from the current password");
        }
        finish("changePassword", errors);
    }

    // 6. Profile PATCH: null = unchanged.
    public void validateUpdateProfile(UpdateProfileRequest request) {
        var errors = check(request);
        personalName(errors, request.name(), false);
        text(errors, "email", request.email());
        if (request.name() == null && request.email() == null) {
            reject(errors, "request", "Supply at least one profile field to update");
        }
        finish("updateProfile", errors);
    }

    // 7. Create project: capability/feature gates belong in the service.
    public void validateCreateProject(CreateProjectRequest request) {
        var errors = check(request);
        text(errors, "projectName", request.projectName());
        finish("createProject", errors);
    }

    // 8. Project PATCH: empty description is allowed to clear it.
    public void validateUpdateProject(UpdateProjectRequest request) {
        var errors = check(request);
        text(errors, "projectName", request.projectName());
        if (request.projectName() == null && request.description() == null) {
            reject(errors, "request", "Supply at least one project field to update");
        }
        finish("updateProject", errors);
    }

    private void fileName(Map<String, String> errors, String field, String name,
                          ProgrammingLanguage language) {
        if (name == null || name.length() > MAX_FILE_NAME_LENGTH ||
                !FILE_NAME_PATTERN.matcher(name).matches() || name.contains("..")) {
            reject(errors, field, "Use a safe filename without directory components");
            return;
        }
        int dot = name.lastIndexOf('.');
        String extension = dot < 0 ? "" : name.substring(dot).toLowerCase(Locale.ROOT);
        boolean supported = switch (extension) {
            case ".java" -> language == null || language == ProgrammingLanguage.JAVA;
            case ".py" -> language == null || language == ProgrammingLanguage.PYTHON;
            case ".js", ".mjs", ".cjs" -> language == null || language == ProgrammingLanguage.JAVASCRIPT;
            default -> false;
        };
        if (!supported) {
            reject(errors, field, "File extension must match a supported source-code language");
        }
    }

    // 9. Code snippet: length in bytes, not just Java String characters.
    public void validateCodeSnippet(CodeSnippetRequest request) {
        var errors = check(request);
        fileName(errors, "fileName", request.fileName(), request.language());
        String code = request.code();
        if (code != null) {
            if (code.length() > MAX_FILE_BYTES ||
                    code.getBytes(StandardCharsets.UTF_8).length > MAX_FILE_BYTES) {
                reject(errors, "code", "Code must not exceed 1 MiB");
            }
            if (code.indexOf('\0') >= 0) {
                reject(errors, "code", "Source code must not contain NUL characters");
            }
        }
        finish("codeSnippet", errors);
    }

    // 10. Multipart uploads: call the overload with the owned project's actual language.
    public void validateFileUpload(FileUploadRequest request) {
        validateFileUpload(request, null);
    }

    public void validateFileUpload(FileUploadRequest request, ProgrammingLanguage language) {
        var errors = check(request);
        List<MultipartFile> files = request.files();
        if (files != null && files.size() <= MAX_FILES) {
            long total = 0;
            Set<String> names = new HashSet<>();
            for (int i = 0; i < files.size(); i++) {
                MultipartFile file = files.get(i);
                String field = "files[" + i + "]";
                if (file == null) {
                    reject(errors, field, "File is required");
                    continue;
                }
                String name = file.getOriginalFilename();
                fileName(errors, field + ".fileName", name, language);
                if (name != null && !names.add(name.toLowerCase(Locale.ROOT))) {
                    reject(errors, field + ".fileName", "Duplicate filename in upload");
                }
                long size = file.getSize();
                if (file.isEmpty() || size <= 0) {
                    reject(errors, field, "File must not be empty");
                } else if (size > MAX_FILE_BYTES) {
                    reject(errors, field, "Each file must not exceed 1 MiB");
                    total = MAX_UPLOAD_BYTES + 1; // avoid overflow from invalid metadata
                } else {
                    total += size;
                }
            }
            if (total > MAX_UPLOAD_BYTES) {
                reject(errors, "files", "Combined files must not exceed 5 MiB");
            }
        }
        finish("fileUpload", errors);
    }

    // 11. GitHub import contract only; does not fetch URLs or enable the deferred feature.
    public void validateGitHubImport(GitHubImportRequest request) {
        var errors = check(request);
        String url = request.repositoryUrl();
        if (url != null && !errors.containsKey("repositoryUrl")) {
            try {
                URI uri = URI.create(url);
                String path = uri.getRawPath();
                boolean valid = "https".equalsIgnoreCase(uri.getScheme())
                        && "github.com".equalsIgnoreCase(uri.getHost())
                        && uri.getPort() == -1 && uri.getRawUserInfo() == null
                        && uri.getRawQuery() == null && uri.getRawFragment() == null
                        && path != null && GITHUB_PATH_PATTERN.matcher(path).matches()
                        && !path.contains("..") && !path.contains("/./") && !path.endsWith("/.");
                if (!valid) reject(errors, "repositoryUrl", "Use an HTTPS github.com owner/repository URL");
            } catch (IllegalArgumentException ex) {
                reject(errors, "repositoryUrl", "Invalid repository URL");
            }
        }
        text(errors, "ref", request.ref());
        finish("githubImport", errors);
    }

    // 12. Review creation: duplicates are rejected before ownership checks or queueing.
    public void validateCreateReview(CreateReviewRequest request) {
        var errors = check(request);
        List<UUID> ids = request.sourceFileIds();
        if (ids != null && ids.size() <= MAX_FILES && new HashSet<>(ids).size() != ids.size()) {
            reject(errors, "sourceFileIds", "Duplicate source file IDs are not allowed");
        }
        finish("createReview", errors);
    }

    public void validateIdempotencyKey(String key) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (key == null || key.length() > MAX_IDEMPOTENCY_KEY_LENGTH ||
                !IDEMPOTENCY_KEY_PATTERN.matcher(key).matches()) {
            reject(errors, "Idempotency-Key", "Supply a valid key of 1 to 100 characters");
        }
        finish("idempotencyKey", errors);
    }

    // 13. Documentation
    public void validateGenerateDocumentation(GenerateDocumentationRequest request) {
        finish("generateDocumentation", check(request));
    }

    // 14. Report export (service enforces supported formats)
    public void validateCreateReportExport(CreateReportExportRequest request) {
        finish("createReportExport", check(request));
    }

    // 15-17. Search and pagination DTOs
    public void validateProjectSearch(ProjectSearchRequest request) {
        finish("projectSearch", check(request));
    }

    public void validateReviewSearch(ReviewSearchRequest request) {
        finish("reviewSearch", check(request));
    }

    public void validateFindingSearch(FindingSearchRequest request) {
        finish("findingSearch", check(request));
    }
}

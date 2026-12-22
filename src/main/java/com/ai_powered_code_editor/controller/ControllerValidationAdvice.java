package com.ai_powered_code_editor.controller;

import com.ai_powered_code_editor.dto.common.ApiErrorResponse;

import com.ai_powered_code_editor.dto.common.FieldErrorResponse;
import com.ai_powered_code_editor.exception.FormValidationException;
import com.ai_powered_code_editor.exception.RecoveryRateLimitExceededException;
import com.ai_powered_code_editor.exception.LoginRateLimitExceededException;
import com.ai_powered_code_editor.exception.LoginRateLimitUnavailableException;

import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@RestControllerAdvice(basePackageClasses=AuthController.class)
@Order(-100)
public class ControllerValidationAdvice {

    @ExceptionHandler(FormValidationException.class)
    public ResponseEntity<ApiErrorResponse> invalidForm(FormValidationException ex) {
        var fields=ex.getErrors().entrySet().stream()
                .map(e->new FieldErrorResponse(e.getKey(),e.getValue())).toList();
        return error(400,"VALIDATION_ERROR","Request validation failed",fields);
    }

    // MethodArgumentNotValidException is a BindException subtype in Spring MVC 6.
    @ExceptionHandler(BindException.class)
    public ResponseEntity<ApiErrorResponse> invalidBinding(BindException ex) {
        var fields=ex.getBindingResult().getFieldErrors().stream()
                .map(f->new FieldErrorResponse(f.getField(),
                        f.isBindingFailure()?"Invalid field value":
                                (f.getDefaultMessage()==null?"Invalid field":f.getDefaultMessage())))
                .toList();
        return error(400,"VALIDATION_ERROR","Request validation failed",fields);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> malformedBody(HttpMessageNotReadableException ex) {
        // Jackson messages may contain raw password, reset token, or code. Never expose them.
        return invalid("request","Malformed or missing request body");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> invalidType(MethodArgumentTypeMismatchException ex) {
        return invalid(ex.getName(),"Invalid parameter type or unsupported value");
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiErrorResponse> missingParam(MissingServletRequestParameterException ex) {
        return invalid(ex.getParameterName(),"Required parameter is missing");
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ApiErrorResponse> missingHeader(MissingRequestHeaderException ex) {
        return invalid(ex.getHeaderName(),"Required header is missing");
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ApiErrorResponse> missingPart(MissingServletRequestPartException ex) {
        return invalid(ex.getRequestPartName(),"Required multipart field is missing");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiErrorResponse> uploadTooLarge(MaxUploadSizeExceededException ex) {
        return error(413,"UPLOAD_TOO_LARGE","Upload exceeds configured size limits",List.of());
    }

    @ExceptionHandler(RecoveryRateLimitExceededException.class)
    public ResponseEntity<ApiErrorResponse> recoveryRateLimit(RecoveryRateLimitExceededException ex) {
        return ResponseEntity.status(429).cacheControl(CacheControl.noStore())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(ex.getRetryAfterSeconds()))
                .body(body(429, "RECOVERY_RATE_LIMIT_EXCEEDED", "Too many password recovery requests", List.of()));
    }

    @ExceptionHandler(LoginRateLimitExceededException.class)
    public ResponseEntity<ApiErrorResponse> rateLimit(LoginRateLimitExceededException ex) {
        return ResponseEntity.status(429).cacheControl(CacheControl.noStore())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .header(HttpHeaders.RETRY_AFTER,Long.toString(ex.getRetryAfterSeconds()))
                .body(body(429,"LOGIN_RATE_LIMIT_EXCEEDED","Too many login attempts",List.of()));
    }

    @ExceptionHandler(LoginRateLimitUnavailableException.class)
    public ResponseEntity<ApiErrorResponse> rateLimitUnavailable(LoginRateLimitUnavailableException ex) {
        return error(503,"LOGIN_RATE_LIMIT_UNAVAILABLE","Login temporarily unavailable",List.of());
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiErrorResponse> invalidAuthentication(AuthenticationException ex) {
        return error(401,"UNAUTHORIZED","Invalid credentials or session",List.of());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiErrorResponse> forbidden(AccessDeniedException ex) {
        return error(403,"FORBIDDEN","Access denied",List.of());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiErrorResponse> conflict(DataIntegrityViolationException ex) {
        return error(409,"CONFLICT","Request conflicts with existing data",List.of());
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiErrorResponse> status(ResponseStatusException ex) {
        int status=ex.getStatusCode().value();
        // No internal exception detail, SQL statement, token or storage path in client-facing errors.
        String detail=switch(status){
            case 400 -> "Invalid request";
            case 401 -> "Invalid credentials or session";
            case 403 -> "Access denied";
            case 404 -> "Resource not found";
            case 409 -> "Operation conflicts with the current resource state";
            case 429 -> "Too many requests";
            case 503 -> "Service temporarily unavailable";
            default -> status>=500?"An internal error occurred":"Request could not be completed";
        };
        String code=switch(status){
            case 400 -> "BAD_REQUEST";
            case 401 -> "UNAUTHORIZED";
            case 403 -> "FORBIDDEN";
            case 404 -> "NOT_FOUND";
            case 409 -> "CONFLICT";
            case 429 -> "RATE_LIMIT_EXCEEDED";
            case 503 -> "SERVICE_UNAVAILABLE";
            default -> "REQUEST_FAILED";
        };
        return error(status,code,detail,List.of());
    }

    private ResponseEntity<ApiErrorResponse> invalid(String field,String message) {
        return error(400,"VALIDATION_ERROR","Request validation failed",
                List.of(new FieldErrorResponse(field,message)));
    }

    private ResponseEntity<ApiErrorResponse> error(int status,String code,String detail,List<FieldErrorResponse> fields) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON).body(body(status,code,detail,fields));
    }

    private ApiErrorResponse body(int status,String code,String detail,List<FieldErrorResponse> fields) {
        HttpStatus known=HttpStatus.resolve(status);
        String title=known==null?"Request failed":known.getReasonPhrase();
        return new ApiErrorResponse(status,title,detail,code,null,fields);
    }
}

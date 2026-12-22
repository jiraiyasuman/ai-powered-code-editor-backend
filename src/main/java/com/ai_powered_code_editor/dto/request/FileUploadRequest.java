package com.ai_powered_code_editor.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;

/** Multipart form DTO for model-attribute binding; byte limits and file validation belong in storage service. */
public record FileUploadRequest(
    @NotEmpty @Size(max = 20) List<@NotNull MultipartFile> files
) {
    @Override
    public String toString() {
        return "FileUploadRequest[redacted]";
    }
}

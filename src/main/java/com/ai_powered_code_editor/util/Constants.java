package com.ai_powered_code_editor.util;

import java.util.regex.Pattern;

public final class Constants {
    private Constants() {}

    public static final int MAX_NAME_LENGTH = 100;
    public static final int MAX_EMAIL_LENGTH = 255;
    public static final int MIN_NEW_PASSWORD_LENGTH = 8;
    public static final int MAX_PASSWORD_BYTES = 72; // Existing BCrypt encoder
    public static final int MAX_RESET_TOKEN_LENGTH = 512;
    public static final int MAX_FILE_NAME_LENGTH = 255;
    public static final int MAX_FILES = 20;
    public static final long MAX_FILE_BYTES = 1024L * 1024;
    public static final long MAX_UPLOAD_BYTES = 5L * MAX_FILE_BYTES;
    public static final int MAX_IDEMPOTENCY_KEY_LENGTH = 100;
    public static final String DEFAULT_PAGE_NO = "0";
    public static final String DEFAULT_PAGE_SIZE = "20";

    // Conservative leaf filename policy. Reject paths, percent escapes and control characters.
    public static final String FILE_NAME_REGEX = "[A-Za-z0-9_][A-Za-z0-9_.-]*";
    public static final String GITHUB_PATH_REGEX =
            "/[A-Za-z0-9_-]+/[A-Za-z0-9_.-]+/?";
    public static final String IDEMPOTENCY_KEY_REGEX = "[A-Za-z0-9._:-]+";
    public static final Pattern FILE_NAME_PATTERN = Pattern.compile(FILE_NAME_REGEX);
    public static final Pattern GITHUB_PATH_PATTERN = Pattern.compile(GITHUB_PATH_REGEX);
    public static final Pattern IDEMPOTENCY_KEY_PATTERN = Pattern.compile(IDEMPOTENCY_KEY_REGEX);
}

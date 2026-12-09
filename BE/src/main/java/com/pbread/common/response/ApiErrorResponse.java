package com.pbread.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.Map;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiErrorResponse {

    private final boolean success;
    private final int status;
    private final String errorCode;
    private final String message;
    private final Map<String, String> fieldErrors;
    private final String path;
    private final Instant timestamp;

    public static ApiErrorResponse of(int status, String errorCode, String message, String path) {
        return of(status, errorCode, message, null, path);
    }

    public static ApiErrorResponse of(
            int status,
            String errorCode,
            String message,
            Map<String, String> fieldErrors,
            String path
    ) {
        return ApiErrorResponse.builder()
                .success(false)
                .status(status)
                .errorCode(errorCode)
                .message(message)
                .fieldErrors(fieldErrors)
                .path(path)
                .timestamp(Instant.now())
                .build();
    }
}

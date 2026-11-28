package com.jobhub.jobportal.dto;

import java.time.LocalDateTime;
import java.util.Map;

/** Consistent error body returned for every failed request. */
public record ErrorResponse(
        LocalDateTime timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> errors
) {
}

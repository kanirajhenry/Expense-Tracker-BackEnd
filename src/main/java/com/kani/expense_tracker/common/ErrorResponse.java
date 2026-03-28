package com.kani.expense_tracker.common;

import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;
import java.util.List;

@Value
@Builder
public class ErrorResponse {

    int status;
    String message;
    String path;
    LocalDateTime timestamp;
    List<FieldError> errors;

    public static ErrorResponse of(int status, String message, String path) {
        return ErrorResponse.builder()
                .status(status)
                .message(message)
                .path(path)
                .timestamp(LocalDateTime.now())
                .build();
    }

    public static ErrorResponse withErrors(int status, String message, String path, List<FieldError> errors) {
        return ErrorResponse.builder()
                .status(status)
                .message(message)
                .path(path)
                .timestamp(LocalDateTime.now())
                .errors(errors)
                .build();
    }

    @Value
    public static class FieldError {
        String field;
        String message;
    }
}

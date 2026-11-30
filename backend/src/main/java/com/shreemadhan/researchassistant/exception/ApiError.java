package com.shreemadhan.researchassistant.exception;

import java.time.LocalDateTime;
import java.util.Map;

/** The JSON body the frontend receives when something goes wrong. */
public record ApiError(
        LocalDateTime timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> fieldErrors
) {
}

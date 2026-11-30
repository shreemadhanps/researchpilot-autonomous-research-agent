package com.shreemadhan.researchassistant.exception;

/**
 * Thrown when arXiv or Gemini fails or returns an invalid response.
 * "retryable" tells the agent whether trying again could help
 * (network error, HTTP 429/5xx) or not (HTTP 400/401/403, bad API key ...).
 */
public class ExternalApiException extends RuntimeException {

    private final boolean retryable;
    private final int statusCode;

    public ExternalApiException(String message, boolean retryable, int statusCode) {
        super(message);
        this.retryable = retryable;
        this.statusCode = statusCode;
    }

    public ExternalApiException(String message, boolean retryable, int statusCode, Throwable cause) {
        super(message, cause);
        this.retryable = retryable;
        this.statusCode = statusCode;
    }

    public boolean isRetryable() { return retryable; }
    public int getStatusCode() { return statusCode; }
}

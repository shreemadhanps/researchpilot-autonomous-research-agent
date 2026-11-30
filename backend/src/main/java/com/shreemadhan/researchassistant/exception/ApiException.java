package com.shreemadhan.researchassistant.exception;

import org.springframework.http.HttpStatus;

/** Base class for errors that should be returned to the frontend with a specific HTTP status. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() { return status; }

    /** 404 */
    public static ApiException notFound(String what, Object id) {
        return new ApiException(HttpStatus.NOT_FOUND, what + " with id " + id + " was not found");
    }

    /** 409 - e.g. duplicate paper, agent already running */
    public static ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, message);
    }

    /** 400 */
    public static ApiException badRequest(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }

    /** 403 - blocked by a safety rule */
    public static ApiException forbidden(String message) {
        return new ApiException(HttpStatus.FORBIDDEN, message);
    }

    /** 423 - locked, used while the kill switch is engaged */
    public static ApiException locked(String message) {
        return new ApiException(HttpStatus.LOCKED, message);
    }
}

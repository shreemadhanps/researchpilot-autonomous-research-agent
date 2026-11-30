package com.shreemadhan.researchassistant.exception;

/** An in-flight HTTP request was cancelled by the kill switch or the execution timeout. */
public class RequestCancelledException extends RuntimeException {
    public RequestCancelledException(String message) {
        super(message);
    }
}

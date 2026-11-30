package com.shreemadhan.researchassistant.agent;

/** A tool failed even after all retries (or failed with a non-retryable error). */
public class ToolExecutionException extends RuntimeException {

    private final String toolName;

    public ToolExecutionException(String toolName, String message, Throwable cause) {
        super(toolName + " failed: " + message, cause);
        this.toolName = toolName;
    }

    public String getToolName() { return toolName; }
}

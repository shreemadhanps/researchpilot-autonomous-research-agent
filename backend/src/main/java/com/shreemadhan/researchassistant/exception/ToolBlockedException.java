package com.shreemadhan.researchassistant.exception;

/** A tool / external call was refused by a safety rule (kill switch, host allow-list ...). */
public class ToolBlockedException extends RuntimeException {
    public ToolBlockedException(String message) {
        super(message);
    }
}

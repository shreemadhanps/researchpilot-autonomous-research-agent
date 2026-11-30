package com.shreemadhan.researchassistant.agent;

/** Thrown inside the agent thread to stop the workflow safely. */
public class AgentStoppedException extends RuntimeException {

    public enum Reason { KILLED, STOPPED, TIMED_OUT }

    private final Reason reason;

    public AgentStoppedException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason getReason() { return reason; }
}

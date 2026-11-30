package com.shreemadhan.researchassistant.agent;

import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The emergency Kill Switch.
 *
 * While engaged:
 *  - HttpGateway refuses every new external call (arXiv, Gemini) - for the agent AND manual API calls.
 *  - ToolExecutor refuses every new tool call.
 *  - AgentOrchestrator refuses to start new runs (manual or scheduled).
 * Engaging it also cancels the HTTP requests that are in flight (see AgentOrchestrator.kill()).
 * It stays engaged until a human resets it from the Agent Monitoring page.
 */
@Component
public class KillSwitch {

    private final AtomicBoolean engaged = new AtomicBoolean(false);
    private volatile String reason;
    private volatile LocalDateTime engagedAt;

    public void engage(String reason) {
        this.reason = (reason == null || reason.isBlank()) ? "Engaged by user" : reason;
        this.engagedAt = LocalDateTime.now();
        engaged.set(true);
    }

    public void reset() {
        engaged.set(false);
        reason = null;
        engagedAt = null;
    }

    public boolean isEngaged() { return engaged.get(); }
    public String getReason() { return reason; }
    public LocalDateTime getEngagedAt() { return engagedAt; }
}

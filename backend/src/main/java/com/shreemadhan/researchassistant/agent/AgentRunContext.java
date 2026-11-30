package com.shreemadhan.researchassistant.agent;

import com.shreemadhan.researchassistant.integration.ArxivPaper;
import com.shreemadhan.researchassistant.service.AnalysisResult;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Everything the agent knows during ONE run: the plan, the intermediate results,
 * counters, and the safety flags (kill switch, stop request, timeout).
 */
public class AgentRunContext {

    private final Long executionId;
    private final Long topicId;
    private final String topicName;
    private final int maxPapers;
    private final String model;
    private final List<PlanStep> plan;
    private final Instant deadline;
    private final KillSwitch killSwitch;

    private volatile boolean stopRequested = false;
    private volatile boolean timedOut = false;

    private int currentStepNumber = 0;

    // intermediate results
    final List<ArxivPaper> freshPapers = new ArrayList<>();
    final Map<String, AnalysisResult> analyses = new LinkedHashMap<>();
    final List<Long> savedPaperIds = new ArrayList<>();
    final List<String> warningMessages = new ArrayList<>();

    // counters
    int papersFound;
    int papersSkipped;
    int notesCreated;
    Long reportId;

    public AgentRunContext(Long executionId, Long topicId, String topicName, int maxPapers, String model,
                           List<PlanStep> plan, Instant deadline, KillSwitch killSwitch) {
        this.executionId = executionId;
        this.topicId = topicId;
        this.topicName = topicName;
        this.maxPapers = maxPapers;
        this.model = model;
        this.plan = plan;
        this.deadline = deadline;
        this.killSwitch = killSwitch;
    }

    /**
     * Safety check - called before EVERY step and EVERY tool call.
     * Throws AgentStoppedException if the agent must not continue.
     */
    public void checkCanContinue() {
        if (killSwitch.isEngaged()) {
            throw new AgentStoppedException(AgentStoppedException.Reason.KILLED,
                    "Kill switch engaged: " + killSwitch.getReason());
        }
        if (stopRequested) {
            throw new AgentStoppedException(AgentStoppedException.Reason.STOPPED, "Stopped by user request");
        }
        if (timedOut || Instant.now().isAfter(deadline)) {
            timedOut = true;
            throw new AgentStoppedException(AgentStoppedException.Reason.TIMED_OUT, "Execution timeout reached");
        }
    }

    /** Waits before a retry, but wakes up immediately (every 100 ms) if the agent must stop. */
    public void pause(long millis) {
        long end = System.currentTimeMillis() + millis;
        while (System.currentTimeMillis() < end) {
            checkCanContinue();
            try {
                Thread.sleep(Math.min(100, Math.max(1, end - System.currentTimeMillis())));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AgentStoppedException(AgentStoppedException.Reason.KILLED, "Agent thread interrupted");
            }
        }
        checkCanContinue();
    }

    public void addWarning(String message) {
        warningMessages.add(message);
    }

    public PlanStep step(int number) {
        return plan.get(number - 1);
    }

    public Long getExecutionId() { return executionId; }
    public Long getTopicId() { return topicId; }
    public String getTopicName() { return topicName; }
    public int getMaxPapers() { return maxPapers; }
    public String getModel() { return model; }
    public List<PlanStep> getPlan() { return plan; }
    public Instant getDeadline() { return deadline; }
    public boolean isStopRequested() { return stopRequested; }
    public void requestStop() { this.stopRequested = true; }
    public boolean isTimedOut() { return timedOut; }
    public void markTimedOut() { this.timedOut = true; }
    public int getCurrentStepNumber() { return currentStepNumber; }
    public void setCurrentStepNumber(int n) { this.currentStepNumber = n; }
    public List<String> getWarningMessages() { return warningMessages; }
    public List<Long> getSavedPaperIds() { return savedPaperIds; }
    public int getPapersFound() { return papersFound; }
    public int getPapersSkipped() { return papersSkipped; }
    public int getPapersAnalysed() { return analyses.size(); }
    public int getNotesCreated() { return notesCreated; }
    public Long getReportId() { return reportId; }
}

package com.shreemadhan.researchassistant.agent;

import com.shreemadhan.researchassistant.dto.Dtos.AgentExecutionDto;
import com.shreemadhan.researchassistant.dto.Dtos.AgentStatusDto;
import com.shreemadhan.researchassistant.entity.*;
import com.shreemadhan.researchassistant.exception.ApiException;
import com.shreemadhan.researchassistant.integration.HttpGateway;
import com.shreemadhan.researchassistant.repository.AgentExecutionRepository;
import com.shreemadhan.researchassistant.service.AgentLogService;
import com.shreemadhan.researchassistant.service.SettingsService;
import com.shreemadhan.researchassistant.service.TopicService;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.*;

/**
 * Controls the agent's life-cycle: start, graceful stop, kill switch, execution timeout.
 *
 * - Runs are executed on ONE background thread ("research-agent"), so only one run at a time.
 * - A watchdog thread enforces the execution timeout.
 * - kill() engages the KillSwitch AND cancels all in-flight HTTP requests, so an active
 *   Gemini/arXiv call is interrupted immediately instead of waiting for it to finish.
 */
@Service
public class AgentOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(AgentOrchestrator.class);

    private final KillSwitch killSwitch;
    private final TaskPlanner planner;
    private final ResearchWorkflow workflow;
    private final AgentTraceWriter traceWriter;
    private final AgentExecutionRepository executionRepository;
    private final TopicService topicService;
    private final SettingsService settingsService;
    private final AgentLogService logService;
    private final HttpGateway httpGateway;
    private final ToolExecutor toolExecutor;
    private final long timeoutSeconds;

    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> daemon(r, "research-agent"));
    private final ScheduledExecutorService watchdog =
            Executors.newSingleThreadScheduledExecutor(r -> daemon(r, "agent-watchdog"));

    private final Object lock = new Object();
    private volatile AgentRunContext current;

    public AgentOrchestrator(KillSwitch killSwitch, TaskPlanner planner, ResearchWorkflow workflow,
                             AgentTraceWriter traceWriter, AgentExecutionRepository executionRepository,
                             TopicService topicService, SettingsService settingsService,
                             AgentLogService logService, HttpGateway httpGateway, ToolExecutor toolExecutor,
                             @Value("${app.agent.execution-timeout-seconds:600}") long timeoutSeconds) {
        this.killSwitch = killSwitch;
        this.planner = planner;
        this.workflow = workflow;
        this.traceWriter = traceWriter;
        this.executionRepository = executionRepository;
        this.topicService = topicService;
        this.settingsService = settingsService;
        this.logService = logService;
        this.httpGateway = httpGateway;
        this.toolExecutor = toolExecutor;
        this.timeoutSeconds = timeoutSeconds;
    }

    // ------------------------------------------------------------------ start

    public AgentExecutionDto start(Long topicId, String topicText, Integer maxPapers, TriggerType trigger) {
        synchronized (lock) {
            if (killSwitch.isEngaged()) {
                throw ApiException.locked("Kill switch is engaged (" + killSwitch.getReason()
                        + "). Reset it on the Agent Monitoring page before starting the agent.");
            }
            if (current != null) {
                throw ApiException.conflict("The agent is already running execution #" + current.getExecutionId());
            }

            ResearchTopic topic;
            if (topicId != null) {
                topic = topicService.find(topicId);
            } else if (topicText != null && !topicText.isBlank()) {
                topic = topicService.getOrCreate(topicText);
            } else {
                throw ApiException.badRequest("Choose a topic or type one");
            }
            int max = Math.max(1, Math.min(20, maxPapers != null ? maxPapers : topic.getMaxPapers()));

            boolean geminiActive = settingsService.geminiActive();
            List<PlanStep> plan = planner.plan(geminiActive);

            AgentExecution e = new AgentExecution();
            e.setTopic(topic);
            e.setTopicName(topic.getName());
            e.setTriggerType(trigger);
            e.setStatus(ExecutionStatus.PENDING);
            e.setPlan(TaskPlanner.serialise(plan));
            e.setTotalSteps(plan.size());
            e.setCurrentStep("Queued");
            e.setStartedAt(LocalDateTime.now());
            e = executionRepository.save(e);

            AgentRunContext ctx = new AgentRunContext(e.getId(), topic.getId(), topic.getName(), max,
                    settingsService.effectiveModel(), plan, Instant.now().plusSeconds(timeoutSeconds), killSwitch);
            current = ctx;

            logService.log(e.getId(), 0, "Planning", "task_planner", "Create plan", LogStatus.INFO,
                    trigger + " run for '" + topic.getName() + "'. " + plan.size() + " steps planned. "
                            + TaskPlanner.explainSelection(geminiActive) + ". Timeout " + timeoutSeconds
                            + " s, max " + toolExecutor.getMaxRetries() + " attempts per tool call.", 1, 0);

            ScheduledFuture<?> timer = watchdog.schedule(() -> onTimeout(ctx), timeoutSeconds, TimeUnit.SECONDS);
            worker.submit(() -> run(ctx, timer));
            return AgentExecutionDto.from(e);
        }
    }

    private void run(AgentRunContext ctx, ScheduledFuture<?> timer) {
        Long id = ctx.getExecutionId();
        ExecutionStatus finalStatus;
        String error = null;
        try {
            setStatus(id, ExecutionStatus.RUNNING);
            workflow.execute(ctx);
            finalStatus = ctx.getWarningMessages().isEmpty()
                    ? ExecutionStatus.COMPLETED : ExecutionStatus.COMPLETED_WITH_WARNINGS;
        } catch (AgentStoppedException e) {
            finalStatus = switch (e.getReason()) {
                case KILLED -> ExecutionStatus.KILLED;
                case STOPPED -> ExecutionStatus.STOPPED;
                case TIMED_OUT -> ExecutionStatus.TIMED_OUT;
            };
            error = e.getMessage();
        } catch (ToolExecutionException e) {
            finalStatus = ExecutionStatus.FAILED;
            error = e.getMessage();
        } catch (Throwable t) {
            log.error("Agent run {} crashed", id, t);
            finalStatus = ExecutionStatus.FAILED;
            error = "Unexpected error: " + t;
        } finally {
            timer.cancel(false);
        }
        finish(ctx, finalStatus, error);
    }

    /** Step 10 + final bookkeeping. Runs for every outcome, also after kill / timeout / failure. */
    private void finish(AgentRunContext ctx, ExecutionStatus status, String error) {
        Long id = ctx.getExecutionId();
        try {
            workflow.updateExecution(ctx, ctx.step(Math.max(1, ctx.getCurrentStepNumber())).name(),
                    isSuccess(status) ? ctx.getPlan().size() - 1 : Math.max(0, ctx.getCurrentStepNumber() - 1));
            AgentExecution e = executionRepository.findById(id).orElseThrow();
            e.setStatus(status);
            e.setErrorMessage(error == null ? null : cut(error, 2000));
            e.setFinishedAt(LocalDateTime.now());
            LogStatus ls = isSuccess(status) ? LogStatus.SUCCESS
                    : status == ExecutionStatus.FAILED ? LogStatus.FAILED : LogStatus.WARNING;
            logService.log(id, 10, ctx.step(10).name(), null, "Finish", ls,
                    "Run finished with status " + status + (error == null ? "" : ": " + error)
                            + ". Found " + ctx.getPapersFound() + ", saved " + ctx.getSavedPaperIds().size()
                            + ", skipped " + ctx.getPapersSkipped() + ", notes " + ctx.getNotesCreated(), 1, 0);
            if (isSuccess(status)) e.setCompletedSteps(ctx.getPlan().size());
            e.setCurrentStep(isSuccess(status) ? "Finished" : "Stopped at: " + e.getCurrentStep());
            e = executionRepository.save(e);
            try {
                String path = traceWriter.write(e);
                e.setTracePath(path);
                executionRepository.save(e);
                logService.log(id, 10, ctx.step(10).name(), "trace_writer", "Write trace", LogStatus.SUCCESS,
                        "Trace written to " + path, 1, 0);
            } catch (Exception traceError) {
                logService.log(id, 10, ctx.step(10).name(), "trace_writer", "Write trace", LogStatus.FAILED,
                        "Could not write trace: " + traceError.getMessage(), 1, 0);
            }
            if (ctx.getTopicId() != null) topicService.markRun(ctx.getTopicId());
        } catch (Exception ex) {
            log.error("Could not finalise execution {}", id, ex);
        } finally {
            synchronized (lock) {
                if (current == ctx) current = null;
            }
        }
    }

    // ------------------------------------------------------- stop / kill / timeout

    /** Graceful stop: the agent finishes the current tool call, then stops before the next one. */
    public AgentStatusDto requestStop() {
        AgentRunContext ctx = current;
        if (ctx == null) throw ApiException.conflict("The agent is not running");
        ctx.requestStop();
        logService.log(ctx.getExecutionId(), ctx.getCurrentStepNumber(), "Control", "agent_control", "Stop",
                LogStatus.INFO, "Stop requested by user - the agent will stop before its next tool call", 1, 0);
        return status();
    }

    /** KILL SWITCH: blocks all new tool calls AND cancels the HTTP calls that are running right now. */
    public AgentStatusDto kill(String reason) {
        killSwitch.engage(reason == null || reason.isBlank() ? "Kill switch pressed by user" : reason);
        int cancelled = httpGateway.cancelAllInFlight();
        AgentRunContext ctx = current;
        logService.log(ctx == null ? null : ctx.getExecutionId(), ctx == null ? null : ctx.getCurrentStepNumber(),
                "Control", "kill_switch", "Engage", LogStatus.BLOCKED,
                "KILL SWITCH ENGAGED (" + killSwitch.getReason() + "). New tool calls are blocked; "
                        + cancelled + " in-flight request(s) cancelled.", 1, 0);
        return status();
    }

    public AgentStatusDto resetKillSwitch() {
        if (current != null) throw ApiException.conflict("Wait until the current run has stopped");
        killSwitch.reset();
        logService.audit("kill_switch", "Reset", LogStatus.INFO, "Kill switch reset by user", 0);
        return status();
    }

    private void onTimeout(AgentRunContext ctx) {
        if (current != ctx) return;
        ctx.markTimedOut();
        int cancelled = httpGateway.cancelAllInFlight();
        logService.log(ctx.getExecutionId(), ctx.getCurrentStepNumber(), "Control", "watchdog", "Timeout",
                LogStatus.WARNING, "Execution timeout of " + timeoutSeconds + " s reached; " + cancelled
                        + " in-flight request(s) cancelled", 1, 0);
    }

    // ------------------------------------------------------------------ status

    public boolean isRunning() {
        return current != null;
    }

    public AgentStatusDto status() {
        AgentRunContext ctx = current;
        AgentExecutionDto exec = executionRepository.findFirstByOrderByIdDesc().map(AgentExecutionDto::from).orElse(null);
        boolean gemini = settingsService.geminiActive();
        return new AgentStatusDto(ctx != null, ctx != null && ctx.isStopRequested(), killSwitch.isEngaged(),
                killSwitch.getReason(), killSwitch.getEngagedAt(), gemini,
                gemini ? "gemini_analysis (" + settingsService.effectiveModel() + ")" : "local_analysis",
                timeoutSeconds, toolExecutor.getMaxRetries(), exec, topicService.scheduled());
    }

    // --------------------------------------------------------- life-cycle hooks

    /** If the app was closed while a run was active, mark that run as FAILED on the next start. */
    @EventListener(ApplicationReadyEvent.class)
    public void recoverInterruptedRuns() {
        for (AgentExecution e : executionRepository.findByStatusIn(List.of(ExecutionStatus.RUNNING, ExecutionStatus.PENDING))) {
            e.setStatus(ExecutionStatus.FAILED);
            e.setErrorMessage("Application was restarted while this run was active");
            e.setFinishedAt(LocalDateTime.now());
            executionRepository.save(e);
        }
    }

    @PreDestroy
    public void shutdown() {
        AgentRunContext ctx = current;
        if (ctx != null) ctx.requestStop();
        httpGateway.cancelAllInFlight();
        worker.shutdown();
        watchdog.shutdownNow();
        try {
            if (!worker.awaitTermination(5, TimeUnit.SECONDS)) worker.shutdownNow();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // ------------------------------------------------------------------ helpers

    private void setStatus(Long id, ExecutionStatus status) {
        AgentExecution e = executionRepository.findById(id).orElseThrow();
        e.setStatus(status);
        executionRepository.save(e);
    }

    private static boolean isSuccess(ExecutionStatus s) {
        return s == ExecutionStatus.COMPLETED || s == ExecutionStatus.COMPLETED_WITH_WARNINGS;
    }

    private static String cut(String s, int max) {
        return s.length() > max ? s.substring(0, max) : s;
    }

    private static Thread daemon(Runnable r, String name) {
        Thread t = new Thread(r, name);
        t.setDaemon(true);
        return t;
    }
}

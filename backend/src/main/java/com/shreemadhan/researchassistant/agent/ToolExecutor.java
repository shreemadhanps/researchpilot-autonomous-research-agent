package com.shreemadhan.researchassistant.agent;

import com.shreemadhan.researchassistant.entity.LogStatus;
import com.shreemadhan.researchassistant.exception.ExternalApiException;
import com.shreemadhan.researchassistant.exception.RequestCancelledException;
import com.shreemadhan.researchassistant.exception.ToolBlockedException;
import com.shreemadhan.researchassistant.service.AgentLogService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.function.Predicate;

/**
 * Runs ONE tool call safely:
 *  1. kill switch / stop / timeout check BEFORE the call
 *  2. allow-list check (ToolRegistry)
 *  3. the call itself
 *  4. result verification
 *  5. retry with growing back-off (limited by app.agent.max-retries)
 *  6. every attempt is written to the audit log (STARTED, SUCCESS, RETRY, FAILED, BLOCKED)
 */
@Component
public class ToolExecutor {

    /** A tool call that may throw any exception. */
    @FunctionalInterface
    public interface ToolCall<T> {
        T call() throws Exception;
    }

    private final ToolRegistry registry;
    private final AgentLogService logService;
    private final int maxRetries;
    private final long backoffMs;

    public ToolExecutor(ToolRegistry registry, AgentLogService logService,
                        @Value("${app.agent.max-retries:3}") int maxRetries,
                        @Value("${app.agent.retry-backoff-ms:2000}") long backoffMs) {
        this.registry = registry;
        this.logService = logService;
        this.maxRetries = Math.max(1, maxRetries);
        this.backoffMs = Math.max(0, backoffMs);
    }

    public int getMaxRetries() { return maxRetries; }

    public <T> T execute(AgentRunContext ctx, String toolName, String action, ToolCall<T> call,
                         Predicate<T> verifier) {
        PlanStep step = ctx.step(ctx.getCurrentStepNumber());
        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            try {
                ctx.checkCanContinue();          // kill switch: no NEW tool call
                registry.require(toolName);      // allow-list
            } catch (AgentStoppedException e) {
                log(ctx, step, toolName, action, LogStatus.BLOCKED, "Tool call blocked: " + e.getMessage(), attempt, 0);
                throw e;
            } catch (ToolBlockedException e) {
                log(ctx, step, toolName, action, LogStatus.BLOCKED, e.getMessage(), attempt, 0);
                throw new ToolExecutionException(toolName, e.getMessage(), e);
            }

            long start = System.currentTimeMillis();
            log(ctx, step, toolName, action, LogStatus.STARTED, "Attempt " + attempt + " of " + maxRetries, attempt, 0);
            String failure;
            boolean retryable;
            Throwable cause;
            try {
                T result = call.call();
                ctx.checkCanContinue(); // a result that arrives after a kill is thrown away
                if (verifier != null && !verifier.test(result)) {
                    throw new ExternalApiException("Result verification failed", true, 0);
                }
                log(ctx, step, toolName, action, LogStatus.SUCCESS, "Result verified" + describe(result),
                        attempt, System.currentTimeMillis() - start);
                return result;
            } catch (AgentStoppedException e) {
                log(ctx, step, toolName, action, LogStatus.BLOCKED, "Interrupted: " + e.getMessage(), attempt,
                        System.currentTimeMillis() - start);
                throw e;
            } catch (RequestCancelledException e) {
                ctx.checkCanContinue(); // throws AgentStoppedException when killed / timed out
                failure = e.getMessage();
                retryable = true;
                cause = e;
            } catch (ToolBlockedException e) {
                ctx.checkCanContinue();
                log(ctx, step, toolName, action, LogStatus.BLOCKED, e.getMessage(), attempt,
                        System.currentTimeMillis() - start);
                throw new ToolExecutionException(toolName, e.getMessage(), e);
            } catch (ExternalApiException e) {
                failure = e.getMessage();
                retryable = e.isRetryable();
                cause = e;
            } catch (Exception e) {
                failure = e.getClass().getSimpleName() + ": " + e.getMessage();
                retryable = false;
                cause = e;
            }

            long took = System.currentTimeMillis() - start;
            if (!retryable || attempt == maxRetries) {
                log(ctx, step, toolName, action, LogStatus.FAILED,
                        failure + (retryable ? " (gave up after " + attempt + " attempts)" : " (not retryable)"),
                        attempt, took);
                throw new ToolExecutionException(toolName, failure, cause);
            }
            long wait = backoffMs * attempt;
            log(ctx, step, toolName, action, LogStatus.RETRY, failure + " - retrying in " + wait + " ms",
                    attempt, took);
            ctx.pause(wait);
        }
        throw new IllegalStateException("unreachable");
    }

    private void log(AgentRunContext ctx, PlanStep step, String tool, String action, LogStatus status,
                     String message, int attempt, long ms) {
        logService.log(ctx.getExecutionId(), step.number(), step.name(), tool, action, status, message, attempt, ms);
    }

    private static String describe(Object result) {
        if (result instanceof java.util.Collection<?> c) return " (" + c.size() + " items)";
        if (result instanceof Boolean b) return " (" + b + ")";
        return "";
    }
}

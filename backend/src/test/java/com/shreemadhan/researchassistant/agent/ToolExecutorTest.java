package com.shreemadhan.researchassistant.agent;

import com.shreemadhan.researchassistant.agent.tools.AgentTool;
import com.shreemadhan.researchassistant.entity.AgentActionLog;
import com.shreemadhan.researchassistant.entity.LogStatus;
import com.shreemadhan.researchassistant.exception.ExternalApiException;
import com.shreemadhan.researchassistant.service.AgentLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/** Tests retry, verification, the allow-list and the kill switch WITHOUT starting Spring. */
class ToolExecutorTest {

    /** Records log calls in memory instead of writing to the database. */
    static class MemoryLog extends AgentLogService {
        final List<LogStatus> statuses = new ArrayList<>();

        MemoryLog() {
            super(null, null, null);
        }

        @Override
        public AgentActionLog log(Long executionId, Integer stepNumber, String stepName, String toolName,
                                  String action, LogStatus status, String message, int attempt, long durationMs) {
            statuses.add(status);
            return new AgentActionLog();
        }
    }

    static class DummyTool implements AgentTool {
        public String name() { return "dummy"; }
        public String description() { return "test tool"; }
    }

    private MemoryLog logs;
    private KillSwitch killSwitch;
    private ToolExecutor executor;
    private AgentRunContext ctx;

    @BeforeEach
    void setUp() {
        logs = new MemoryLog();
        killSwitch = new KillSwitch();
        executor = new ToolExecutor(new ToolRegistry(List.of(new DummyTool())), logs, 3, 10);
        ctx = new AgentRunContext(1L, 1L, "topic", 3, "model", new TaskPlanner().plan(false),
                Instant.now().plusSeconds(60), killSwitch);
        ctx.setCurrentStepNumber(2);
    }

    @Test
    void retriesThenSucceeds() {
        AtomicInteger calls = new AtomicInteger();
        String result = executor.execute(ctx, "dummy", "test", () -> {
            if (calls.incrementAndGet() < 3) throw new ExternalApiException("busy", true, 503);
            return "ok";
        }, r -> r.equals("ok"));
        assertEquals("ok", result);
        assertEquals(3, calls.get());
        assertEquals(2, logs.statuses.stream().filter(s -> s == LogStatus.RETRY).count());
        assertTrue(logs.statuses.contains(LogStatus.SUCCESS));
    }

    @Test
    void stopsAfterMaxRetries() {
        AtomicInteger calls = new AtomicInteger();
        assertThrows(ToolExecutionException.class, () -> executor.execute(ctx, "dummy", "test", () -> {
            calls.incrementAndGet();
            throw new ExternalApiException("busy", true, 503);
        }, null));
        assertEquals(3, calls.get());
        assertTrue(logs.statuses.contains(LogStatus.FAILED));
    }

    @Test
    void nonRetryableErrorFailsImmediately() {
        AtomicInteger calls = new AtomicInteger();
        assertThrows(ToolExecutionException.class, () -> executor.execute(ctx, "dummy", "test", () -> {
            calls.incrementAndGet();
            throw new ExternalApiException("bad key", false, 401);
        }, null));
        assertEquals(1, calls.get());
    }

    @Test
    void failedVerificationIsRetried() {
        AtomicInteger calls = new AtomicInteger();
        String result = executor.execute(ctx, "dummy", "test",
                () -> calls.incrementAndGet() == 1 ? "" : "valid", r -> !r.isEmpty());
        assertEquals("valid", result);
        assertEquals(2, calls.get());
    }

    @Test
    void killSwitchBlocksNewToolCalls() {
        killSwitch.engage("test");
        AtomicInteger calls = new AtomicInteger();
        AgentStoppedException e = assertThrows(AgentStoppedException.class,
                () -> executor.execute(ctx, "dummy", "test", calls::incrementAndGet, null));
        assertEquals(AgentStoppedException.Reason.KILLED, e.getReason());
        assertEquals(0, calls.get());
        assertTrue(logs.statuses.contains(LogStatus.BLOCKED));
    }

    @Test
    void unknownToolIsRefused() {
        assertThrows(ToolExecutionException.class, () -> executor.execute(ctx, "delete_everything", "x", () -> 1, null));
    }

    @Test
    void destructiveToolCannotBeRegistered() {
        AgentTool evil = new AgentTool() {
            public String name() { return "wipe_db"; }
            public String description() { return "deletes data"; }
            public boolean destructive() { return true; }
        };
        assertThrows(IllegalStateException.class, () -> new ToolRegistry(List.of(evil)));
    }
}

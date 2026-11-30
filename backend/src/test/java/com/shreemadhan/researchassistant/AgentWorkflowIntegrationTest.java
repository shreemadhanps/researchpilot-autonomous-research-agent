package com.shreemadhan.researchassistant;

import com.shreemadhan.researchassistant.agent.AgentOrchestrator;
import com.shreemadhan.researchassistant.agent.KillSwitch;
import com.shreemadhan.researchassistant.dto.Dtos.AgentExecutionDto;
import com.shreemadhan.researchassistant.entity.*;
import com.shreemadhan.researchassistant.exception.ApiException;
import com.shreemadhan.researchassistant.repository.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * END-TO-END test of the autonomous workflow: trigger -> arXiv -> duplicates -> Gemini -> H2 ->
 * notes -> report -> trace. arXiv and Gemini are replaced by FakeExternalApis (a local web server),
 * everything else is the real application code with a real (in-memory) H2 database.
 */
@SpringBootTest
class AgentWorkflowIntegrationTest {

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", () -> "jdbc:h2:mem:agenttest;DB_CLOSE_DELAY=-1");
        r.add("app.arxiv.base-url", () -> FakeExternalApis.baseUrl() + "/api/query");
        r.add("app.gemini.base-url", () -> FakeExternalApis.baseUrl() + "/v1beta");
        r.add("app.gemini.api-key", () -> "test-key-1234567890");
        r.add("app.gemini.model", () -> "test-model");
        r.add("app.arxiv.min-interval-ms", () -> "0");
        r.add("app.agent.retry-backoff-ms", () -> "50");
        r.add("app.agent.traces-dir", () -> "target/test-traces");
        r.add("app.scheduler.initial-delay-ms", () -> "3600000");
        r.add("app.scheduler.poll-ms", () -> "3600000");
    }

    @Autowired AgentOrchestrator orchestrator;
    @Autowired KillSwitch killSwitch;
    @Autowired AgentExecutionRepository executionRepository;
    @Autowired AgentActionLogRepository logRepository;
    @Autowired ResearchPaperRepository paperRepository;
    @Autowired PaperAnalysisRepository analysisRepository;
    @Autowired ResearchNoteRepository noteRepository;
    @Autowired ResearchReportRepository reportRepository;

    @AfterEach
    void cleanUp() throws Exception {
        FakeExternalApis.geminiDelayMs = 0;
        FakeExternalApis.GEMINI_FAILURES_TO_SIMULATE.set(0);
        for (int i = 0; i < 100 && orchestrator.isRunning(); i++) Thread.sleep(100);
        killSwitch.reset();
    }

    @Test
    void completeUnattendedRun_thenDuplicatesAreSkipped() throws Exception {
        FakeExternalApis.GEMINI_FAILURES_TO_SIMULATE.set(1); // first Gemini call fails -> retry must fix it

        AgentExecutionDto started = orchestrator.start(null, "dense retrieval", 3, TriggerType.SCHEDULED);
        AgentExecution done = waitForFinish(started.id());

        assertEquals(ExecutionStatus.COMPLETED_WITH_WARNINGS, done.getStatus(),
                "warnings expected because paper 3 contains a prompt injection");
        assertEquals(10, done.getCompletedSteps());
        assertEquals(3, done.getPapersFound());
        assertEquals(3, done.getPapersSaved());
        assertEquals(3, done.getPapersAnalysed());
        assertEquals(3, done.getNotesCreated());
        assertNotNull(done.getReportId());
        assertTrue(reportRepository.findById(done.getReportId()).orElseThrow().getContent().contains("dense retrieval"));

        // analyses were made by Gemini (fake) and the injection was detected
        List<PaperAnalysis> analyses = analysisRepository.findAll();
        assertTrue(analyses.stream().allMatch(a -> a.getAnalysedBy().equals("gemini:test-model")));
        assertTrue(analyses.stream().anyMatch(a -> a.getInjectionWarnings() > 0));

        // every step + tool call is in the audit log, including the retry
        List<AgentActionLog> logs = logRepository.findByExecutionIdOrderByIdAsc(started.id());
        assertTrue(logs.stream().anyMatch(l -> l.getStatus() == LogStatus.RETRY && "gemini_analysis".equals(l.getToolName())));
        assertTrue(logs.stream().anyMatch(l -> "arxiv_search".equals(l.getToolName()) && l.getStatus() == LogStatus.SUCCESS));
        assertTrue(logs.stream().anyMatch(l -> "report_generator".equals(l.getToolName()) && l.getStatus() == LogStatus.SUCCESS));

        // trace file written
        assertNotNull(done.getTracePath());
        assertTrue(Files.exists(Path.of(done.getTracePath())));

        // SECOND RUN, same topic: everything is a duplicate, nothing new is saved
        long papersBefore = paperRepository.count();
        AgentExecution second = waitForFinish(orchestrator.start(null, "dense retrieval", 3, TriggerType.MANUAL).id());
        assertEquals(ExecutionStatus.COMPLETED, second.getStatus());
        assertEquals(3, second.getPapersSkipped());
        assertEquals(0, second.getPapersSaved());
        assertEquals(papersBefore, paperRepository.count());
    }

    @Test
    void killSwitchInterruptsActiveGeminiCall() throws Exception {
        FakeExternalApis.geminiDelayMs = 20_000; // Gemini "hangs" for 20 s
        AgentExecutionDto started = orchestrator.start(null, "kill switch topic", 3, TriggerType.MANUAL);

        // wait until the agent is inside a Gemini call
        for (int i = 0; i < 100; i++) {
            boolean inGemini = logRepository.findByExecutionIdOrderByIdAsc(started.id()).stream()
                    .anyMatch(l -> "gemini_analysis".equals(l.getToolName()) && l.getStatus() == LogStatus.STARTED);
            if (inGemini) break;
            Thread.sleep(100);
        }
        long killedAt = System.currentTimeMillis();
        orchestrator.kill("test kill");

        AgentExecution done = waitForFinish(started.id());
        long took = System.currentTimeMillis() - killedAt;
        assertEquals(ExecutionStatus.KILLED, done.getStatus());
        assertTrue(took < 5000, "the in-flight Gemini call must be cancelled, not awaited (took " + took + " ms)");
        assertEquals(0, done.getPapersSaved());

        // while engaged, nothing can start
        ApiException blocked = assertThrows(ApiException.class,
                () -> orchestrator.start(null, "another topic", 1, TriggerType.MANUAL));
        assertEquals(423, blocked.getStatus().value());
    }

    @Test
    void stopRequestEndsRunGracefully() throws Exception {
        FakeExternalApis.geminiDelayMs = 1500;
        AgentExecutionDto started = orchestrator.start(null, "graceful stop topic", 3, TriggerType.MANUAL);
        Thread.sleep(800);
        orchestrator.requestStop();
        AgentExecution done = waitForFinish(started.id());
        assertEquals(ExecutionStatus.STOPPED, done.getStatus());
    }

    private AgentExecution waitForFinish(Long id) throws InterruptedException {
        for (int i = 0; i < 300; i++) {
            AgentExecution e = executionRepository.findById(id).orElseThrow();
            if (e.getFinishedAt() != null && !orchestrator.isRunning()) return e;
            Thread.sleep(100);
        }
        fail("Execution " + id + " did not finish in 30 seconds");
        return null;
    }
}

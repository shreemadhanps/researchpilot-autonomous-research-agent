package com.shreemadhan.researchassistant.agent;

import com.shreemadhan.researchassistant.agent.tools.*;
import com.shreemadhan.researchassistant.entity.AgentExecution;
import com.shreemadhan.researchassistant.entity.LogStatus;
import com.shreemadhan.researchassistant.entity.ResearchNote;
import com.shreemadhan.researchassistant.entity.ResearchPaper;
import com.shreemadhan.researchassistant.entity.ResearchReport;
import com.shreemadhan.researchassistant.integration.ArxivPaper;
import com.shreemadhan.researchassistant.repository.AgentExecutionRepository;
import com.shreemadhan.researchassistant.security.PromptInjectionGuard;
import com.shreemadhan.researchassistant.service.AgentLogService;
import com.shreemadhan.researchassistant.service.AnalysisResult;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * The 10-step autonomous research workflow.
 * It runs on the agent's background thread (see AgentOrchestrator) without any human input.
 *
 *  1 Receive topic            6 Extract objectives / methods / findings / limitations
 *  2 Search arXiv             7 Save papers + analyses in H2
 *  3 Validate metadata        8 Generate research notes
 *  4 Check duplicates         9 Generate research report
 *  5 Analyse (Gemini/local)  10 Record execution trace (done by the orchestrator)
 */
@Component
public class ResearchWorkflow {

    private final ToolExecutor executor;
    private final AgentLogService logService;
    private final AgentExecutionRepository executionRepository;
    private final PromptInjectionGuard guard;
    private final ArxivSearchTool arxivTool;
    private final DuplicateCheckTool duplicateTool;
    private final GeminiAnalysisTool geminiTool;
    private final LocalAnalysisTool localTool;
    private final PaperStorageTool storageTool;
    private final NoteGenerationTool noteTool;
    private final ReportGenerationTool reportTool;

    public ResearchWorkflow(ToolExecutor executor, AgentLogService logService,
                            AgentExecutionRepository executionRepository, PromptInjectionGuard guard,
                            ArxivSearchTool arxivTool, DuplicateCheckTool duplicateTool,
                            GeminiAnalysisTool geminiTool, LocalAnalysisTool localTool,
                            PaperStorageTool storageTool, NoteGenerationTool noteTool,
                            ReportGenerationTool reportTool) {
        this.executor = executor;
        this.logService = logService;
        this.executionRepository = executionRepository;
        this.guard = guard;
        this.arxivTool = arxivTool;
        this.duplicateTool = duplicateTool;
        this.geminiTool = geminiTool;
        this.localTool = localTool;
        this.storageTool = storageTool;
        this.noteTool = noteTool;
        this.reportTool = reportTool;
    }

    public void execute(AgentRunContext ctx) {
        // ---------- STEP 1: receive topic
        begin(ctx, 1);
        String topic = guard.sanitizeTopic(ctx.getTopicName());
        if (topic.length() < 2) {
            throw new ToolExecutionException(TaskPlanner.INTERNAL, "Topic is empty after sanitising", null);
        }
        info(ctx, "Topic received: '" + topic + "' (max " + ctx.getMaxPapers() + " papers, deadline "
                + ctx.getDeadline() + ")");
        done(ctx, 1);

        // ---------- STEP 2: search arXiv
        begin(ctx, 2);
        List<ArxivPaper> found = executor.execute(ctx, ArxivSearchTool.NAME,
                "Search arXiv for '" + topic + "'", () -> arxivTool.search(topic, ctx.getMaxPapers()),
                Objects::nonNull);
        ctx.papersFound = found.size();
        if (found.isEmpty()) warn(ctx, "arXiv returned no papers for '" + topic + "'");
        done(ctx, 2);

        // ---------- STEP 3: retrieve + validate metadata
        begin(ctx, 3);
        List<ArxivPaper> valid = new ArrayList<>();
        for (ArxivPaper p : found) {
            if (p.isValid()) valid.add(p);
            else warn(ctx, "Discarded invalid arXiv record '" + p.externalId() + "' (missing title/abstract)");
        }
        info(ctx, valid.size() + " of " + found.size() + " records passed validation");
        done(ctx, 3);

        // ---------- STEP 4: duplicates
        begin(ctx, 4);
        Set<String> seenInThisRun = new HashSet<>();
        for (ArxivPaper p : valid) {
            Boolean dup = executor.execute(ctx, DuplicateCheckTool.NAME, "Check " + p.externalId(),
                    () -> duplicateTool.isDuplicate(p), Objects::nonNull);
            if (dup || !seenInThisRun.add(p.externalId())) {
                ctx.papersSkipped++;
                log(ctx, DuplicateCheckTool.NAME, "Skip " + p.externalId(), LogStatus.SKIPPED,
                        "Already in library: " + p.title());
            } else {
                ctx.freshPapers.add(p);
            }
        }
        info(ctx, ctx.freshPapers.size() + " new papers, " + ctx.papersSkipped + " duplicates skipped");
        done(ctx, 4);

        // ---------- STEP 5: analyse
        begin(ctx, 5);
        String selected = ctx.step(5).toolName();
        boolean geminiUsable = GeminiAnalysisTool.NAME.equals(selected);
        for (ArxivPaper p : ctx.freshPapers) {
            AnalysisResult r = null;
            if (geminiUsable) {
                try {
                    r = executor.execute(ctx, GeminiAnalysisTool.NAME, "Analyse " + p.externalId(),
                            () -> geminiTool.analyse(p.title(), p.summary(), ctx.getModel()),
                            AnalysisResult::isComplete);
                } catch (ToolExecutionException e) {
                    geminiUsable = false; // do not keep hammering a failing service
                    warn(ctx, "Gemini failed (" + e.getMessage() + "). Switching to local_analysis for the rest of this run");
                }
            }
            if (r == null) {
                r = executor.execute(ctx, LocalAnalysisTool.NAME, "Analyse " + p.externalId(),
                        () -> localTool.analyse(p.title(), p.summary()), AnalysisResult::isComplete);
            }
            if (r.injectionWarnings() > 0) {
                warn(ctx, "Prompt-injection patterns neutralised in " + p.externalId() + ": " + r.injectionRules());
            }
            ctx.analyses.put(p.externalId(), r);
        }
        done(ctx, 5);

        // ---------- STEP 6: verify extracted insights
        begin(ctx, 6);
        int complete = 0;
        for (Map.Entry<String, AnalysisResult> e : ctx.analyses.entrySet()) {
            AnalysisResult r = e.getValue();
            if (r.isComplete()) complete++;
            else warn(ctx, "Analysis of " + e.getKey() + " is incomplete");
        }
        info(ctx, "Objectives, methodology, findings and limitations extracted for " + complete + " of "
                + ctx.analyses.size() + " papers");
        done(ctx, 6);

        // ---------- STEP 7: save
        begin(ctx, 7);
        for (ArxivPaper p : ctx.freshPapers) {
            AnalysisResult r = ctx.analyses.get(p.externalId());
            if (r == null) continue;
            ResearchPaper saved = executor.execute(ctx, PaperStorageTool.NAME, "Save " + p.externalId(),
                    () -> storageTool.save(ctx.getTopicId(), p, r), storageTool::verifyStored);
            if (saved == null) {
                ctx.papersSkipped++;
                log(ctx, PaperStorageTool.NAME, "Skip " + p.externalId(), LogStatus.SKIPPED,
                        "Became a duplicate while the agent was running");
            } else {
                ctx.savedPaperIds.add(saved.getId());
            }
        }
        done(ctx, 7);

        // ---------- STEP 8: notes
        begin(ctx, 8);
        for (Long paperId : ctx.savedPaperIds) {
            ResearchNote note = executor.execute(ctx, NoteGenerationTool.NAME, "Create note for paper #" + paperId,
                    () -> noteTool.createFor(paperId, ctx.getTopicName()), n -> n != null && n.getId() != null);
            if (note != null) ctx.notesCreated++;
        }
        done(ctx, 8);

        // ---------- STEP 9: report
        begin(ctx, 9);
        ResearchReport report = executor.execute(ctx, ReportGenerationTool.NAME, "Generate run report",
                () -> reportTool.generate(ctx.getExecutionId(), ctx.getTopicId(), ctx.getSavedPaperIds(),
                        ctx.getPapersFound(), ctx.getPapersSkipped(), ctx.getNotesCreated(),
                        ctx.getWarningMessages()),
                r -> r != null && r.getId() != null && r.getContent() != null && !r.getContent().isBlank());
        ctx.reportId = report.getId();
        done(ctx, 9);

        // ---------- STEP 10: trace (written in AgentOrchestrator.finish)
        begin(ctx, 10);
    }

    // ------------------------------------------------------------ helpers

    private void begin(AgentRunContext ctx, int number) {
        ctx.checkCanContinue();
        ctx.setCurrentStepNumber(number);
        PlanStep s = ctx.step(number);
        updateExecution(ctx, s.name(), number - 1);
        logService.log(ctx.getExecutionId(), number, s.name(), s.toolName(), "Step started", LogStatus.INFO,
                "Step " + number + "/" + ctx.getPlan().size() + ": " + s.name(), 1, 0);
    }

    private void done(AgentRunContext ctx, int number) {
        updateExecution(ctx, ctx.step(number).name(), number);
    }

    /** Persists progress so the monitoring page can show the live step and counters. */
    void updateExecution(AgentRunContext ctx, String currentStep, int completedSteps) {
        AgentExecution e = executionRepository.findById(ctx.getExecutionId()).orElseThrow();
        e.setCurrentStep(currentStep);
        e.setCompletedSteps(completedSteps);
        e.setPapersFound(ctx.getPapersFound());
        e.setPapersSkipped(ctx.getPapersSkipped());
        e.setPapersAnalysed(ctx.getPapersAnalysed());
        e.setPapersSaved(ctx.getSavedPaperIds().size());
        e.setNotesCreated(ctx.getNotesCreated());
        e.setWarnings(ctx.getWarningMessages().size());
        e.setReportId(ctx.getReportId());
        executionRepository.save(e);
    }

    private void info(AgentRunContext ctx, String message) {
        PlanStep s = ctx.step(ctx.getCurrentStepNumber());
        logService.log(ctx.getExecutionId(), s.number(), s.name(), null, "Info", LogStatus.INFO, message, 1, 0);
    }

    private void warn(AgentRunContext ctx, String message) {
        ctx.addWarning(message);
        PlanStep s = ctx.step(ctx.getCurrentStepNumber());
        logService.log(ctx.getExecutionId(), s.number(), s.name(), null, "Warning", LogStatus.WARNING, message, 1, 0);
    }

    private void log(AgentRunContext ctx, String tool, String action, LogStatus status, String message) {
        PlanStep s = ctx.step(ctx.getCurrentStepNumber());
        logService.log(ctx.getExecutionId(), s.number(), s.name(), tool, action, status, message, 1, 0);
    }
}

package com.shreemadhan.researchassistant.agent;

import com.shreemadhan.researchassistant.agent.tools.*;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Task planning + tool selection.
 * Builds the 10-step plan for a research run and chooses the analysis tool:
 * Gemini when a key is configured and AI is enabled, otherwise the offline analyser.
 */
@Component
public class TaskPlanner {

    public static final String INTERNAL = "internal";

    public List<PlanStep> plan(boolean geminiAvailable) {
        String analysisTool = geminiAvailable ? GeminiAnalysisTool.NAME : LocalAnalysisTool.NAME;
        return List.of(
                new PlanStep(1, "Receive research topic", INTERNAL),
                new PlanStep(2, "Search arXiv", ArxivSearchTool.NAME),
                new PlanStep(3, "Retrieve and validate paper metadata", INTERNAL),
                new PlanStep(4, "Check for duplicate papers", DuplicateCheckTool.NAME),
                new PlanStep(5, "Analyse papers", analysisTool),
                new PlanStep(6, "Extract objectives, methodology, findings, limitations", INTERNAL),
                new PlanStep(7, "Save papers and analyses to H2", PaperStorageTool.NAME),
                new PlanStep(8, "Generate research notes", NoteGenerationTool.NAME),
                new PlanStep(9, "Generate research report", ReportGenerationTool.NAME),
                new PlanStep(10, "Record execution trace", "trace_writer"));
    }

    public static String explainSelection(boolean geminiAvailable) {
        return geminiAvailable
                ? "Selected gemini_analysis (Gemini key configured and AI enabled); local_analysis is the fallback"
                : "Selected local_analysis because Gemini is not configured or AI is disabled in Settings";
    }

    /** Stored in AgentExecution.plan as "name::tool|name::tool|..." */
    public static String serialise(List<PlanStep> plan) {
        StringBuilder sb = new StringBuilder();
        for (PlanStep s : plan) {
            if (!sb.isEmpty()) sb.append('|');
            sb.append(s.name()).append("::").append(s.toolName());
        }
        return sb.toString();
    }
}

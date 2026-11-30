package com.shreemadhan.researchassistant.agent.tools;

import com.shreemadhan.researchassistant.service.AnalysisResult;
import com.shreemadhan.researchassistant.service.LocalHeuristicAnalyzer;
import org.springframework.stereotype.Component;

/** Tool: offline keyword-based analysis. Selected when Gemini is not available or keeps failing. */
@Component
public class LocalAnalysisTool implements AgentTool {

    public static final String NAME = "local_analysis";

    private final LocalHeuristicAnalyzer analyzer;

    public LocalAnalysisTool(LocalHeuristicAnalyzer analyzer) {
        this.analyzer = analyzer;
    }

    @Override public String name() { return NAME; }
    @Override public String description() { return "Offline heuristic analysis (no AI) - fallback when Gemini is unavailable"; }

    public AnalysisResult analyse(String title, String abstractText) {
        return analyzer.analyse(title, abstractText, "ABSTRACT");
    }
}

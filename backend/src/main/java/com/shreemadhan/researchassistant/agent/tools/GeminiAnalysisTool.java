package com.shreemadhan.researchassistant.agent.tools;

import com.shreemadhan.researchassistant.service.AnalysisResult;
import com.shreemadhan.researchassistant.service.GeminiAnalyzer;
import org.springframework.stereotype.Component;

/** Tool: analyses a paper's abstract with Gemini (prompt-injection protected). */
@Component
public class GeminiAnalysisTool implements AgentTool {

    public static final String NAME = "gemini_analysis";

    private final GeminiAnalyzer analyzer;

    public GeminiAnalysisTool(GeminiAnalyzer analyzer) {
        this.analyzer = analyzer;
    }

    @Override public String name() { return NAME; }
    @Override public String description() { return "Summarises a paper and extracts objectives, methods, findings, limitations with Gemini"; }

    public AnalysisResult analyse(String title, String abstractText, String model) {
        return analyzer.analyse(title, abstractText, "ABSTRACT", model);
    }
}

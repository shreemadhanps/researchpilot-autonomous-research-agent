package com.shreemadhan.researchassistant.service;

import java.util.List;

/** Output of an analyser (Gemini or the local fallback) before it is stored in the database. */
public record AnalysisResult(
        String summary,
        String objectives,
        String methodology,
        String findings,
        String limitations,
        List<String> keywords,
        String analysedBy,
        String basedOn,
        int injectionWarnings,
        List<String> injectionRules) {

    /** Result verification used by the agent: all key sections must be present. */
    public boolean isComplete() {
        return notBlank(summary) && notBlank(objectives) && notBlank(methodology)
                && notBlank(findings) && notBlank(limitations)
                && keywords != null && !keywords.isEmpty();
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}

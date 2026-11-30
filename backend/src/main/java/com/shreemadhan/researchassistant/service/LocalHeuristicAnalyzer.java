package com.shreemadhan.researchassistant.service;

import com.shreemadhan.researchassistant.security.PromptInjectionGuard;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Offline fallback analyser - NO AI involved.
 * Used when no Gemini key is configured, when AI is switched off in Settings,
 * or when Gemini keeps failing during an agent run.
 * It picks sentences by keyword rules, so results are clearly labelled "local-heuristic".
 */
@Component
public class LocalHeuristicAnalyzer {

    public static final String NAME = "local-heuristic";

    private static final Pattern SENTENCE_SPLIT = Pattern.compile("(?<=[.!?])\\s+(?=[A-Z0-9])");

    private static final List<String> OBJECTIVE_WORDS = List.of("we propose", "this paper", "we present",
            "we introduce", "aim", "goal", "objective", "we study", "we investigate", "we address", "in this work");
    private static final List<String> METHOD_WORDS = List.of("method", "approach", "framework", "we use",
            "using", "model", "dataset", "experiment", "architecture", "algorithm", "trained", "we train", "based on");
    private static final List<String> FINDING_WORDS = List.of("result", "show", "demonstrate", "outperform",
            "achieve", "improve", "find", "found", "reveal", "state-of-the-art", "accuracy", "significantly");
    private static final List<String> LIMITATION_WORDS = List.of("limitation", "however", "future work",
            "only", "cannot", "challenge", "remains", "drawback", "restricted", "not yet");

    private static final Set<String> STOP = Set.of(
            "the", "and", "for", "that", "with", "this", "from", "are", "was", "were", "which", "their", "these",
            "have", "has", "been", "our", "can", "also", "such", "than", "into", "more", "other", "they", "its",
            "use", "using", "used", "between", "both", "while", "where", "when", "over", "via", "based", "show",
            "shows", "paper", "propose", "proposed", "approach", "method", "methods", "results", "work", "new",
            "two", "one", "however", "well", "each", "however,", "not", "but", "how", "what", "many", "most",
            "may", "data", "model", "models", "study", "present", "different", "provide", "first", "only");

    private final PromptInjectionGuard guard;

    public LocalHeuristicAnalyzer(PromptInjectionGuard guard) {
        this.guard = guard;
    }

    public AnalysisResult analyse(String title, String text, String basedOn) {
        PromptInjectionGuard.ScanResult scan = guard.scan(text);
        String clean = guard.neutralize(text == null ? "" : text).replaceAll("\\s+", " ").trim();
        if (clean.length() > 60000) clean = clean.substring(0, 60000);

        List<String> sentences = Arrays.stream(SENTENCE_SPLIT.split(clean))
                .map(String::trim)
                .filter(s -> s.length() > 25 && s.length() < 600)
                .toList();

        String summary = sentences.isEmpty() ? clean.substring(0, Math.min(400, clean.length()))
                : String.join(" ", sentences.subList(0, Math.min(3, sentences.size())));

        String objectives = pick(sentences, OBJECTIVE_WORDS, 2, "Objective not explicitly stated in the text.");
        String methodology = pick(sentences, METHOD_WORDS, 2, "Methodology not explicitly described in the text.");
        String findings = pick(sentences, FINDING_WORDS, 3, "No explicit findings detected in the text.");
        String limitations = pick(sentences, LIMITATION_WORDS, 2,
                "No limitations are explicitly stated (heuristic analysis - check the full paper).");

        List<String> keywords = keywords((title == null ? "" : title + " ") + clean, 8);
        if (keywords.isEmpty()) keywords = List.of("research");

        return new AnalysisResult(summary, objectives, methodology, findings, limitations, keywords,
                NAME, basedOn, scan.matchCount(), scan.matchedRules());
    }

    private String pick(List<String> sentences, List<String> words, int max, String fallback) {
        List<String> hits = new ArrayList<>();
        for (String s : sentences) {
            String lower = s.toLowerCase(Locale.ROOT);
            if (words.stream().anyMatch(lower::contains)) {
                hits.add(s);
                if (hits.size() >= max) break;
            }
        }
        return hits.isEmpty() ? fallback : hits.stream().map(h -> "- " + h).collect(Collectors.joining("\n"));
    }

    /** Most frequent meaningful words (and two-word phrases) in the text. */
    List<String> keywords(String text, int max) {
        String[] words = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\- ]", " ").split("\\s+");
        Map<String, Integer> freq = new HashMap<>();
        for (int i = 0; i < words.length; i++) {
            String w = words[i];
            if (isContentWord(w)) {
                freq.merge(w, 1, Integer::sum);
                if (i + 1 < words.length && isContentWord(words[i + 1])) {
                    freq.merge(w + " " + words[i + 1], 2, Integer::sum); // phrases weigh more
                }
            }
        }
        return freq.entrySet().stream()
                .filter(e -> e.getValue() >= 2)
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey)
                .filter(new HashSet<String>()::add)
                .limit(max)
                .toList();
    }

    private boolean isContentWord(String w) {
        return w.length() > 3 && !STOP.contains(w) && !w.matches("\\d+");
    }
}

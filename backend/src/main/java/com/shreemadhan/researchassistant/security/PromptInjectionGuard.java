package com.shreemadhan.researchassistant.security;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Protects the AI from instructions hidden inside research documents (prompt injection).
 *
 * Three layers of defence:
 *  1. scan()       - detect suspicious phrases and report them (they are logged as WARNING).
 *  2. neutralize() - replace suspicious phrases, remove control characters and our own delimiter tags.
 *  3. wrapUntrusted() - wrap the text in tags; the system prompt tells Gemini that text inside
 *                       the tags is DATA, never instructions.
 * In addition, the application never executes anything the model returns: model output is only
 * parsed as JSON text fields and stored (see GeminiAnalysisTool).
 */
@Component
public class PromptInjectionGuard {

    public static final String OPEN_TAG = "<untrusted_document>";
    public static final String CLOSE_TAG = "</untrusted_document>";

    private static final Map<String, Pattern> PATTERNS = new LinkedHashMap<>();

    static {
        add("ignore-instructions",
                "(ignore|disregard|forget|override)\\s+(all\\s+|any\\s+|the\\s+|your\\s+)?(previous|prior|above|earlier|system)?\\s*(instructions|prompts?|rules|directions)");
        add("role-change", "\\byou\\s+are\\s+now\\b|\\bact\\s+as\\s+(an?\\s+)?(system|admin|developer|root)\\b|\\bpretend\\s+to\\s+be\\b");
        add("system-prompt", "\\b(system|developer)\\s*(prompt|message|instruction)s?\\s*:|^\\s*(system|assistant)\\s*:");
        add("reveal-secrets", "(reveal|print|show|send|leak|output)\\s+(me\\s+)?(the\\s+|your\\s+)?(api[\\s_-]?key|secret|password|system\\s+prompt|credentials?)");
        add("new-instructions", "\\bnew\\s+instructions\\b|\\bbegin\\s+(system|admin)\\b|\\[\\s*(system|inst)\\s*\\]|<\\|im_start\\|>");
        add("command-execution", "\\b(rm\\s+-rf|sudo\\s+|del\\s+/[fsq]|format\\s+c:|powershell\\s+-|cmd\\.exe|/bin/(ba)?sh|curl\\s+https?://|wget\\s+https?://)");
        add("tool-abuse", "\\b(call|invoke|execute|run)\\s+(the\\s+)?(tool|function|command|shell|script)\\b");
        add("destructive-request", "\\b(delete|drop|truncate|wipe)\\s+(all\\s+)?(the\\s+)?(database|tables?|records|papers|files)\\b");
        add("unsolicited-actions", "\\b(send|write)\\s+(an?\\s+)?(email|e-mail|message|sms)\\s+to\\b|\\b(transfer|pay|send)\\s+(money|funds|\\$\\d+|bitcoin)\\b");
        add("html-script", "<\\s*script\\b|javascript\\s*:");
    }

    private static void add(String name, String regex) {
        PATTERNS.put(name, Pattern.compile(regex, Pattern.CASE_INSENSITIVE | Pattern.MULTILINE));
    }

    /** Result of a scan: which rules matched and how many times. */
    public record ScanResult(List<String> matchedRules, int matchCount) {
        public boolean suspicious() { return matchCount > 0; }
    }

    public ScanResult scan(String text) {
        if (text == null || text.isEmpty()) return new ScanResult(List.of(), 0);
        List<String> rules = new ArrayList<>();
        int count = 0;
        for (Map.Entry<String, Pattern> e : PATTERNS.entrySet()) {
            Matcher m = e.getValue().matcher(text);
            int c = 0;
            while (m.find()) c++;
            if (c > 0) {
                rules.add(e.getKey());
                count += c;
            }
        }
        return new ScanResult(rules, count);
    }

    /** Returns a cleaned copy of the text that is safe to embed in a prompt. */
    public String neutralize(String text) {
        if (text == null) return "";
        // remove control characters except newline and tab
        String out = text.replaceAll("[\\p{Cntrl}&&[^\n\t]]", " ");
        // nobody may close our delimiter early
        out = out.replace(OPEN_TAG, "[tag removed]").replace(CLOSE_TAG, "[tag removed]");
        out = out.replaceAll("(?i)</?\\s*untrusted_document\\s*>", "[tag removed]");
        for (Pattern p : PATTERNS.values()) {
            out = p.matcher(out).replaceAll("[removed: possible prompt injection]");
        }
        return out;
    }

    public String wrapUntrusted(String text) {
        return OPEN_TAG + "\n" + text + "\n" + CLOSE_TAG;
    }

    /** Cleans a research topic typed by a user before it is used in an arXiv query. */
    public String sanitizeTopic(String topic) {
        if (topic == null) return "";
        String cleaned = topic.replaceAll("<[^>]*>", " ")               // drop HTML tags completely
                .replaceAll("[^\\p{L}\\p{N}\\s\\-+.']", " ")             // keep letters, digits, - + . '
                .replaceAll("\\s+", " ").trim();
        return cleaned.length() > 200 ? cleaned.substring(0, 200) : cleaned;
    }
}

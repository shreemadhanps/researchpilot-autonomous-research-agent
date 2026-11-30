package com.shreemadhan.researchassistant.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/**
 * Removes API keys from any text before it is logged, stored or returned to the browser.
 * Safety rule: "Do not expose API keys."
 */
@Component
public class SecretMasker {

    /** Google API keys start with "AIza" followed by 35 characters. */
    private static final Pattern GOOGLE_KEY = Pattern.compile("AIza[0-9A-Za-z_\\-]{35}");
    /** key=xxxx inside URLs */
    private static final Pattern KEY_PARAM = Pattern.compile("(?i)(key|api[_-]?key|token)=([^&\\s\"']+)");

    private final String configuredKey;

    public SecretMasker(@Value("${app.gemini.api-key:}") String configuredKey) {
        this.configuredKey = configuredKey == null ? "" : configuredKey.trim();
    }

    public String mask(String text) {
        if (text == null) return null;
        String out = text;
        if (configuredKey.length() >= 6) {
            out = out.replace(configuredKey, "****");
        }
        out = GOOGLE_KEY.matcher(out).replaceAll("AIza****");
        out = KEY_PARAM.matcher(out).replaceAll("$1=****");
        return out;
    }

    /** Shows only the last 4 characters, e.g. "****abcd". */
    public String preview(String key) {
        if (key == null || key.isBlank()) return "";
        String k = key.trim();
        return k.length() <= 4 ? "****" : "****" + k.substring(k.length() - 4);
    }
}

package com.shreemadhan.researchassistant.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shreemadhan.researchassistant.exception.ExternalApiException;
import com.shreemadhan.researchassistant.security.SecretMasker;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpRequest;
import java.util.List;
import java.util.Map;

/**
 * Calls the Gemini REST API (generateContent).
 * The key is sent in the "x-goog-api-key" HEADER (not in the URL) so it never appears in logs.
 */
@Component
public class GeminiClient {

    private final HttpGateway gateway;
    private final ObjectMapper mapper;
    private final SecretMasker masker;
    private final String apiKey;
    private final String defaultModel;
    private final String baseUrl;

    public GeminiClient(HttpGateway gateway, ObjectMapper mapper, SecretMasker masker,
                        @Value("${app.gemini.api-key:}") String apiKey,
                        @Value("${app.gemini.model:gemini-3.5-flash}") String defaultModel,
                        @Value("${app.gemini.base-url}") String baseUrl) {
        this.gateway = gateway;
        this.mapper = mapper;
        this.masker = masker;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.defaultModel = defaultModel;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    public boolean isConfigured() {
        return !apiKey.isBlank() && !apiKey.startsWith("your_");
    }

    public String getDefaultModel() { return defaultModel; }

    public String maskedKey() { return masker.preview(apiKey); }

    /**
     * Sends one prompt and returns the model's text answer (expected to be JSON).
     *
     * @param model             model name, or null for the default
     * @param systemInstruction rules for the model
     * @param userText          the (already sanitised) user content
     * @param responseSchema    JSON schema the answer must follow
     */
    public String generateJson(String model, String systemInstruction, String userText,
                               Map<String, Object> responseSchema) {
        if (!isConfigured()) {
            throw new ExternalApiException("Gemini API key is not configured", false, 0);
        }
        String m = (model == null || model.isBlank()) ? defaultModel : model;
        if (!m.matches("[a-zA-Z0-9._-]+")) {
            throw new ExternalApiException("Invalid model name", false, 0);
        }

        Map<String, Object> body = Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", systemInstruction))),
                "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", userText)))),
                "generationConfig", Map.of(
                        "temperature", 0.2,
                        "responseMimeType", "application/json",
                        "responseSchema", responseSchema));

        String json;
        try {
            json = mapper.writeValueAsString(body);
        } catch (Exception e) {
            throw new ExternalApiException("Could not build Gemini request", false, 0, e);
        }

        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/models/" + m + ":generateContent"))
                .timeout(gateway.getRequestTimeout())
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();

        HttpGateway.HttpResult result = gateway.send(request);
        int status = result.status();
        if (status == 429 || status >= 500) {
            throw new ExternalApiException("Gemini is busy or rate-limited (HTTP " + status + ")", true, status);
        }
        if (status != 200) {
            throw new ExternalApiException("Gemini returned HTTP " + status + ": " + errorMessage(result.body()),
                    false, status);
        }
        return extractText(result.body());
    }

    /** Validates the Gemini response structure and returns the generated text. */
    String extractText(String body) {
        JsonNode root;
        try {
            root = mapper.readTree(body);
        } catch (Exception e) {
            throw new ExternalApiException("Gemini returned invalid JSON", true, 200, e);
        }
        JsonNode block = root.path("promptFeedback").path("blockReason");
        if (!block.isMissingNode() && !block.asText().isBlank()) {
            throw new ExternalApiException("Gemini blocked the prompt: " + block.asText(), false, 200);
        }
        JsonNode candidates = root.path("candidates");
        if (!candidates.isArray() || candidates.isEmpty()) {
            throw new ExternalApiException("Gemini response contained no candidates", true, 200);
        }
        StringBuilder sb = new StringBuilder();
        for (JsonNode part : candidates.get(0).path("content").path("parts")) {
            if (part.has("text")) sb.append(part.get("text").asText());
        }
        if (sb.isEmpty()) {
            throw new ExternalApiException("Gemini response contained no text", true, 200);
        }
        return sb.toString();
    }

    private String errorMessage(String body) {
        try {
            return masker.mask(mapper.readTree(body).path("error").path("message").asText("unknown error"));
        } catch (Exception e) {
            return "unknown error";
        }
    }
}

package com.shreemadhan.researchassistant.integration;

import com.shreemadhan.researchassistant.exception.ExternalApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Calls the public arXiv API: https://info.arxiv.org/help/api/
 * No API key is needed. arXiv asks for max. one request every 3 seconds, so we rate-limit.
 */
@Component
public class ArxivClient {

    private static final Set<String> SORTS = Set.of("relevance", "submittedDate", "lastUpdatedDate");

    private final HttpGateway gateway;
    private final String baseUrl;
    private final long minIntervalMs;
    private long lastCallAt = 0;

    public ArxivClient(HttpGateway gateway,
                       @Value("${app.arxiv.base-url}") String baseUrl,
                       @Value("${app.arxiv.min-interval-ms:3000}") long minIntervalMs) {
        this.gateway = gateway;
        this.baseUrl = baseUrl;
        this.minIntervalMs = minIntervalMs;
    }

    public List<ArxivPaper> search(String topic, int maxResults, String sortBy) {
        if (topic == null || topic.isBlank()) throw new IllegalArgumentException("Topic must not be empty");
        int max = Math.max(1, Math.min(maxResults, 50));
        String sort = SORTS.contains(sortBy) ? sortBy : "relevance";

        String url = baseUrl
                + "?search_query=" + URLEncoder.encode(buildQuery(topic), StandardCharsets.UTF_8)
                + "&start=0&max_results=" + max
                + "&sortBy=" + sort + "&sortOrder=descending";

        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(gateway.getRequestTimeout())
                .header("User-Agent", "ResearchAssistant/1.0 (student project)")
                .header("Accept", "application/atom+xml")
                .GET()
                .build();

        waitForRateLimit();
        HttpGateway.HttpResult result = gateway.send(request);

        if (result.status() == 429 || result.status() >= 500) {
            throw new ExternalApiException("arXiv is busy (HTTP " + result.status() + ")", true, result.status());
        }
        if (result.status() != 200) {
            throw new ExternalApiException("arXiv returned HTTP " + result.status(), false, result.status());
        }
        return ArxivAtomParser.parse(result.body());
    }

    /** "graph neural networks" -> all:graph AND all:neural AND all:networks */
    static String buildQuery(String topic) {
        return Arrays.stream(topic.trim().split("\\s+"))
                .map(w -> w.replaceAll("[^\\p{L}\\p{N}\\-.]", ""))
                .filter(w -> !w.isEmpty())
                .limit(8)
                .map(w -> "all:" + w)
                .collect(Collectors.joining(" AND "));
    }

    private synchronized void waitForRateLimit() {
        long wait = lastCallAt + minIntervalMs - System.currentTimeMillis();
        if (wait > 0) {
            try {
                Thread.sleep(wait);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        lastCallAt = System.currentTimeMillis();
    }
}

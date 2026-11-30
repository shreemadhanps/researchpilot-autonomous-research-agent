package com.shreemadhan.researchassistant.integration;

import com.shreemadhan.researchassistant.agent.KillSwitch;
import com.shreemadhan.researchassistant.exception.ExternalApiException;
import com.shreemadhan.researchassistant.exception.RequestCancelledException;
import com.shreemadhan.researchassistant.exception.ToolBlockedException;
import com.shreemadhan.researchassistant.security.SecretMasker;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.*;

/**
 * The ONLY door from this application to the internet.
 *
 * Safety features:
 *  - Host allow-list: only the configured arXiv and Gemini hosts can be called.
 *    The app therefore cannot send e-mails, post messages or call payment services.
 *  - Kill switch: no new request starts while it is engaged.
 *  - In-flight requests are tracked so the kill switch / timeout can cancel them.
 *  - Timeouts on connect and on every request.
 *  - Redirects are not followed (a redirect could lead outside the allow-list).
 */
@Component
public class HttpGateway {

    /** Simple result object: HTTP status code + body text + content type. */
    public record HttpResult(int status, String body, String contentType) {
    }

    private final HttpClient client;
    private final KillSwitch killSwitch;
    private final SecretMasker masker;
    private final Set<String> allowedHosts;
    private final Duration requestTimeout;
    private final Set<CompletableFuture<?>> inFlight = ConcurrentHashMap.newKeySet();

    public HttpGateway(@Value("${app.arxiv.base-url}") String arxivBaseUrl,
                       @Value("${app.gemini.base-url}") String geminiBaseUrl,
                       @Value("${app.agent.http-timeout-seconds:60}") long timeoutSeconds,
                       KillSwitch killSwitch,
                       SecretMasker masker) {
        this.killSwitch = killSwitch;
        this.masker = masker;
        this.requestTimeout = Duration.ofSeconds(timeoutSeconds);
        // Set.copyOf tolerates the same host twice (e.g. both on localhost in tests); Set.of would throw
        this.allowedHosts = Set.copyOf(java.util.List.of(hostOf(arxivBaseUrl), hostOf(geminiBaseUrl)));
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    public Duration getRequestTimeout() { return requestTimeout; }

    public HttpResult send(HttpRequest request) {
        if (killSwitch.isEngaged()) {
            throw new ToolBlockedException("Kill switch is engaged - external call blocked");
        }
        String host = request.uri().getHost() == null ? "" : request.uri().getHost().toLowerCase(Locale.ROOT);
        if (!allowedHosts.contains(host)) {
            throw new ToolBlockedException("Host '" + host + "' is not on the allow-list " + allowedHosts);
        }

        CompletableFuture<HttpResponse<String>> future =
                client.sendAsync(request, HttpResponse.BodyHandlers.ofString());
        inFlight.add(future);
        try {
            HttpResponse<String> response = future.get(requestTimeout.toSeconds() + 5, TimeUnit.SECONDS);
            String type = response.headers().firstValue("content-type").orElse("");
            return new HttpResult(response.statusCode(), response.body(), type);
        } catch (CancellationException e) {
            throw new RequestCancelledException("External request was cancelled (kill switch or timeout)");
        } catch (TimeoutException e) {
            future.cancel(true);
            throw new ExternalApiException("Request to " + host + " timed out", true, 0);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            future.cancel(true);
            throw new RequestCancelledException("External request was interrupted");
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof HttpTimeoutException) {
                throw new ExternalApiException("Request to " + host + " timed out", true, 0, cause);
            }
            if (cause instanceof IOException) {
                throw new ExternalApiException("Network error calling " + host + ": "
                        + masker.mask(String.valueOf(cause.getMessage())), true, 0, cause);
            }
            throw new ExternalApiException("Error calling " + host + ": "
                    + masker.mask(String.valueOf(cause)), false, 0, cause);
        } finally {
            inFlight.remove(future);
        }
    }

    /** Cancels every HTTP request that is currently running. Returns how many were cancelled. */
    public int cancelAllInFlight() {
        int cancelled = 0;
        for (CompletableFuture<?> f : inFlight) {
            if (f.cancel(true)) cancelled++;
        }
        return cancelled;
    }

    public int inFlightCount() { return inFlight.size(); }

    private static String hostOf(String url) {
        String host = URI.create(url).getHost();
        if (host == null) throw new IllegalArgumentException("Invalid base URL: " + url);
        return host.toLowerCase(Locale.ROOT);
    }
}

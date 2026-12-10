package com.trustcal.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.List;

/**
 * Calls an OpenAI-compatible /chat/completions endpoint (DeepSeek by default; OpenAI, Qwen and
 * others work as entries in llm.profiles). Uses only the JDK HTTP client.
 */
@Component
public class OpenAiCompatibleChatClient implements ChatClient {

    /** How long to wait for the connection itself; the model profile's timeout-seconds covers the whole request. */
    static final int CONNECT_TIMEOUT_SECONDS = 10;

    private final LlmSettings settings;
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(CONNECT_TIMEOUT_SECONDS)).build();

    public OpenAiCompatibleChatClient(LlmSettings settings) {
        this.settings = settings;
    }

    @Override
    public Reply complete(List<Message> messages, double temperature, boolean jsonMode) throws LlmException {
        if (!settings.isConfigured()) {
            throw new LlmException("No API key configured (set LLM_API_KEY or create backend/local-secrets.yml)");
        }
        ObjectNode body = mapper.createObjectNode();
        body.put("model", settings.getModel());
        body.put("temperature", temperature);
        body.put("max_tokens", settings.getMaxTokens());
        body.put("stream", false);
        if (jsonMode) {
            body.putObject("response_format").put("type", "json_object");
        }
        ArrayNode msgs = body.putArray("messages");
        for (Message m : messages) {
            msgs.addObject().put("role", m.role()).put("content", m.content());
        }

        String url = settings.getBaseUrl().replaceAll("/+$", "") + "/chat/completions";
        HttpRequest request;
        try {
            request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(settings.getTimeoutSeconds()))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + settings.getApiKey())
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                    .build();
        } catch (IOException | IllegalArgumentException e) {
            throw new LlmException("Could not build the request: " + e.getMessage(), e);
        }

        HttpResponse<String> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new LlmException(describeFailure(e, url, settings.getTimeoutSeconds()), e, isRetryable(e));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("Interrupted", e);
        }

        if (response.statusCode() != 200) {
            int code = response.statusCode();
            // 429 (rate limited) and 5xx (server trouble) may pass on a second try; 400/401/404 will not
            throw new LlmException("HTTP " + code + ": " + shorten(response.body()), null, code == 429 || code >= 500);
        }
        try {
            JsonNode root = mapper.readTree(response.body());
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            if (content.isMissingNode() || content.isNull() || content.asText().isBlank()) {
                throw new LlmException("The model returned an empty reply");
            }
            String returnedModel = root.path("model").isTextual() ? root.path("model").asText() : null;
            String fingerprint = root.path("system_fingerprint").isTextual() ? root.path("system_fingerprint").asText() : null;
            return new Reply(content.asText(), returnedModel, fingerprint);
        } catch (IOException e) {
            throw new LlmException("Unreadable response: " + shorten(response.body()), e);
        }
    }

    /**
     * Says which step failed. HttpConnectTimeoutException is a subclass of HttpTimeoutException,
     * so it must be checked first: otherwise a server that cannot be reached at all (wrong
     * host in base-url, a firewall dropping packets) is reported as a slow model.
     */
    static String describeFailure(IOException e, String url, int requestTimeoutSeconds) {
        if (e instanceof HttpConnectTimeoutException) {
            return "Could not connect to " + url + " within " + CONNECT_TIMEOUT_SECONDS
                    + " s. Check the model's base URL and that the server is running.";
        }
        if (e instanceof HttpTimeoutException) {
            return "The model did not answer within " + requestTimeoutSeconds + " s";
        }
        String why = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
        return "Could not reach " + url + " (" + why + "). Check the model's base URL and your connection.";
    }

    /** Could not connect at all: worth one more try. The model being too slow: not retried. */
    static boolean isRetryable(IOException e) {
        return e instanceof HttpConnectTimeoutException || !(e instanceof HttpTimeoutException);
    }

    private static String shorten(String s) {
        if (s == null) return "";
        return s.length() > 300 ? s.substring(0, 300) + "..." : s;
    }
}

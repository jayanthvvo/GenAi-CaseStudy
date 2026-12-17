package com.cityreporter.ai.client;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Corporate OpenAI-compatible REST client supporting Chat Completions with
 * Function Calling (/chat/completions) and Embeddings (/embeddings).
 */
@Component
public class OpenAiApiClient {

    private static final Logger log = LoggerFactory.getLogger(OpenAiApiClient.class);
    private static final String DEFAULT_BASE_URL = "https://openai.generative.engine.capgemini.com/v1";
    private static final String DEFAULT_MODEL = "openai.gpt-4o";
    private static final String DEFAULT_EMBEDDING_MODEL = "text-embedding-3-small";
    private static final int EMBEDDING_DIMENSION = 1536;

    @Value("${openai.api.key:your_corporate_openai_api_key_here}")
    private String apiKey;

    @Value("${openai.base-url:https://openai.generative.engine.capgemini.com/v1}")
    private String baseUrl = DEFAULT_BASE_URL;

    @Value("${openai.model:openai.gpt-4o}")
    private String model = DEFAULT_MODEL;

    @Value("${openai.embedding-model:text-embedding-3-small}")
    private String embeddingModel = DEFAULT_EMBEDDING_MODEL;

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public OpenAiApiClient(@Qualifier("generalRestClient") RestClient restClient, ObjectMapper objectMapper) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
    }

    public boolean isApiKeyConfigured() {
        return apiKey != null
                && !apiKey.isBlank()
                && !apiKey.contains("your_corporate_openai_api_key_here")
                && !apiKey.contains("your_openai_api_key_here")
                && !apiKey.contains("your_gemini_api_key_here");
    }

    public String getModel() {
        return (model != null && !model.isBlank()) ? model : DEFAULT_MODEL;
    }

    public String getBaseUrl() {
        return (baseUrl != null && !baseUrl.isBlank()) ? baseUrl : DEFAULT_BASE_URL;
    }

    public record FunctionCallPart(String id, String name, Map<String, Object> args) implements Serializable {}

    public record ToolTurnResult(
            boolean success,
            Map<String, Object> rawModelContent,
            List<FunctionCallPart> functionCalls,
            String text,
            String errorMessage,
            int promptTokens,
            int completionTokens,
            int totalTokens
    ) implements Serializable {
        public static ToolTurnResult failure(String errorMessage) {
            return new ToolTurnResult(false, Collections.emptyMap(), Collections.emptyList(), "", errorMessage, 0, 0, 0);
        }
    }

    /**
     * Executes a single OpenAI /chat/completions turn with function-calling tool definitions
     * and preserves the raw assistant message (including tool_calls) for subsequent tool turns.
     */
    public ToolTurnResult generateWithTools(
            String systemInstruction,
            List<Map<String, Object>> messagesHistory,
            List<Map<String, Object>> functionDeclarations
    ) {
        if (!isApiKeyConfigured()) {
            return ToolTurnResult.failure("OPENAI_API_KEY is not configured.");
        }

        try {
            String url = resolveEndpoint("/chat/completions");

            List<Map<String, Object>> messages = new ArrayList<>();
            if (systemInstruction != null && !systemInstruction.isBlank()) {
                messages.add(Map.of("role", "system", "content", systemInstruction));
            }
            if (messagesHistory != null) {
                messages.addAll(messagesHistory);
            }

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("model", getModel());
            payload.put("messages", messages);
            payload.put("temperature", 0.2);

            if (functionDeclarations != null && !functionDeclarations.isEmpty()) {
                List<Map<String, Object>> openAiTools = new ArrayList<>();
                for (Map<String, Object> decl : functionDeclarations) {
                    openAiTools.add(Map.of(
                            "type", "function",
                            "function", decl
                    ));
                }
                payload.put("tools", openAiTools);
                payload.put("tool_choice", "auto");
            }

            String responseJson = restClient.post()
                    .uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Authorization", "Bearer " + apiKey.trim())
                    .body(payload)
                    .retrieve()
                    .body(String.class);

            if (responseJson == null || responseJson.isBlank()) {
                return ToolTurnResult.failure("Empty response received from OpenAI API.");
            }

            JsonNode root = objectMapper.readTree(responseJson);
            if (root.has("error") && !root.get("error").isNull()) {
                String apiErr = root.path("error").path("message").asText("");
                if (apiErr.isBlank()) {
                    apiErr = root.path("error").toString();
                }
                return ToolTurnResult.failure("OpenAI API returned error: " + apiErr);
            }

            JsonNode usage = root.path("usage");
            int promptTokens = usage.path("prompt_tokens").asInt(0);
            int completionTokens = usage.path("completion_tokens").asInt(0);
            int totalTokens = usage.path("total_tokens").asInt(promptTokens + completionTokens);

            JsonNode choices = root.path("choices");
            if (!choices.isArray() || choices.isEmpty()) {
                return ToolTurnResult.failure("OpenAI returned no response choices.");
            }

            JsonNode firstChoice = choices.get(0);
            String finishReason = firstChoice.path("finish_reason").asText("");
            if ("content_filter".equalsIgnoreCase(finishReason)) {
                return ToolTurnResult.failure("Corporate OpenAI gateway blocked the response via content filter.");
            }

            JsonNode messageNode = firstChoice.path("message");
            if (messageNode.isMissingNode() || !messageNode.isObject()) {
                return ToolTurnResult.failure("OpenAI response choice missing message object.");
            }

            List<FunctionCallPart> functionCalls = new ArrayList<>();
            JsonNode toolCallsNode = messageNode.path("tool_calls");
            if (toolCallsNode.isArray() && !toolCallsNode.isEmpty()) {
                if ("length".equalsIgnoreCase(finishReason)) {
                    return ToolTurnResult.failure("OpenAI response truncated mid-tool-call (finish_reason=length).");
                }
                int idx = 0;
                for (JsonNode tc : toolCallsNode) {
                    String callId = tc.path("id").asText("");
                    if (callId.isBlank()) {
                        callId = "call_" + idx;
                    }
                    JsonNode fnNode = tc.path("function");
                    String fnName = fnNode.path("name").asText("");
                    Map<String, Object> fnArgs = parseToolArguments(fnNode.get("arguments"));
                    if (!fnName.isBlank()) {
                        functionCalls.add(new FunctionCallPart(callId, fnName, fnArgs));
                    }
                    idx++;
                }
            }

            JsonNode contentNode = messageNode.get("content");
            String text = (contentNode != null && contentNode.isTextual())
                    ? contentNode.asText("").trim()
                    : "";

            // Sanitize assistant message before preserving in multi-turn history (omit null/refusal fields)
            Map<String, Object> rawModelContent = new LinkedHashMap<>();
            rawModelContent.put("role", "assistant");
            if (!functionCalls.isEmpty()) {
                rawModelContent.put("content", !text.isEmpty() ? text : null);
                rawModelContent.put("tool_calls", objectMapper.convertValue(
                        toolCallsNode, new TypeReference<List<Map<String, Object>>>() {}));
            } else {
                rawModelContent.put("content", text);
            }

            return new ToolTurnResult(
                    true,
                    rawModelContent,
                    functionCalls,
                    text,
                    null,
                    promptTokens,
                    completionTokens,
                    totalTokens
            );
        } catch (RestClientResponseException rre) {
            String body = rre.getResponseBodyAsString();
            String msg = "OpenAI API HTTP " + rre.getStatusCode().value() + ": " + extractApiError(body, rre.getMessage());
            log.warn("OpenAI generateWithTools failed: {}", msg);
            return ToolTurnResult.failure(msg);
        } catch (Exception e) {
            log.warn("OpenAI generateWithTools failed: {}", e.getMessage());
            return ToolTurnResult.failure("OpenAI API request failed: " + e.getMessage());
        }
    }

    public String generateText(String systemInstruction, String userMessage) {
        if (!isApiKeyConfigured()) {
            return null;
        }
        ToolTurnResult result = generateWithTools(
                systemInstruction,
                List.of(Map.of("role", "user", "content", userMessage != null ? userMessage : "")),
                Collections.emptyList()
        );
        return result.success() ? result.text() : null;
    }

    public record EmbeddingOutcome(float[] vector, boolean fallback) {}

    public float[] embedContent(String text) {
        return embedContentWithMeta(text).vector();
    }

    public EmbeddingOutcome embedContentWithMeta(String text) {
        if (!isApiKeyConfigured()) {
            log.info("No active OPENAI_API_KEY detected; using deterministic civic hash embedding.");
            return new EmbeddingOutcome(generateMockEmbedding(text), true);
        }

        try {
            String url = resolveEndpoint("/embeddings");
            String embModel = (embeddingModel != null && !embeddingModel.isBlank())
                    ? embeddingModel
                    : DEFAULT_EMBEDDING_MODEL;

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("model", embModel);
            payload.put("input", text != null ? text : "");

            String responseJson = restClient.post()
                    .uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Authorization", "Bearer " + apiKey.trim())
                    .body(payload)
                    .retrieve()
                    .body(String.class);

            if (responseJson != null) {
                JsonNode root = objectMapper.readTree(responseJson);
                JsonNode data = root.path("data");
                if (data.isArray() && !data.isEmpty()) {
                    JsonNode embNode = data.get(0).path("embedding");
                    if (embNode.isArray() && embNode.size() > 0) {
                        float[] vector = new float[embNode.size()];
                        for (int i = 0; i < embNode.size(); i++) {
                            vector[i] = (float) embNode.get(i).asDouble();
                        }
                        return new EmbeddingOutcome(vector, false);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("OpenAI /embeddings failed ({}); using deterministic hash embedding.", e.getMessage());
        }

        return new EmbeddingOutcome(generateMockEmbedding(text), true);
    }

    private String resolveEndpoint(String suffix) {
        String base = getBaseUrl().trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + suffix;
    }

    private Map<String, Object> parseToolArguments(JsonNode argsNode) {
        if (argsNode == null || argsNode.isNull() || argsNode.isMissingNode()) {
            return new LinkedHashMap<>();
        }
        if (argsNode.isObject()) {
            return objectMapper.convertValue(argsNode, new TypeReference<Map<String, Object>>() {});
        }
        String raw = argsNode.asText("").trim();
        if (raw.isEmpty()) {
            return new LinkedHashMap<>();
        }
        try {
            return objectMapper.readValue(raw, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            throw new IllegalArgumentException("Malformed OpenAI tool arguments JSON: " + e.getMessage(), e);
        }
    }

    private String extractApiError(String body, String fallback) {
        if (body == null || body.isBlank()) return fallback;
        try {
            JsonNode root = objectMapper.readTree(body);
            String msg = root.path("error").path("message").asText("");
            if (!msg.isBlank()) return msg;
            String detail = root.path("message").asText("");
            if (!detail.isBlank()) return detail;
        } catch (Exception ignored) {}
        return fallback;
    }

    private float[] generateMockEmbedding(String text) {
        float[] vector = new float[EMBEDDING_DIMENSION];
        if (text == null || text.isBlank()) {
            return vector;
        }

        Set<String> stopwords = Set.of("the", "a", "an", "and", "or", "in", "on", "at", "to", "for", "with", "is", "are", "was", "were", "of", "by", "as", "from", "be", "it", "this", "that");
        String[] words = text.toLowerCase().split("[^a-zA-Z0-9]+");
        if (words.length == 0) {
            return vector;
        }

        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            for (String word : words) {
                if (word.length() < 2 || stopwords.contains(word)) continue;
                byte[] hash = md.digest(word.getBytes(StandardCharsets.UTF_8));
                int idx = (((hash[0] & 0xFF) << 24)
                        | ((hash[1] & 0xFF) << 16)
                        | ((hash[2] & 0xFF) << 8)
                        | (hash[3] & 0xFF)) & 0x7FFFFFFF;
                vector[idx % EMBEDDING_DIMENSION] += 1.0f;
            }

            double sumSq = 0.0;
            for (float val : vector) {
                sumSq += val * val;
            }
            double norm = Math.sqrt(sumSq);
            if (norm > 0) {
                for (int i = 0; i < EMBEDDING_DIMENSION; i++) {
                    vector[i] /= (float) norm;
                }
            }
        } catch (Exception e) {
            Arrays.fill(vector, 0.001f);
        }
        return vector;
    }
}

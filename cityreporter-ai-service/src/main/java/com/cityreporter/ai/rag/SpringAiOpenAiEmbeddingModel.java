package com.cityreporter.ai.rag;

import com.cityreporter.ai.client.OpenAiApiClient;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.stereotype.Component;

/**
 * Spring AI EmbeddingModel implementation backed by the corporate OpenAI /embeddings endpoint.
 */
@Component
public class SpringAiOpenAiEmbeddingModel implements EmbeddingModel {

    private final OpenAiApiClient openAiClient;
    private final AtomicBoolean recentFallback = new AtomicBoolean(false);

    public SpringAiOpenAiEmbeddingModel(OpenAiApiClient openAiClient) {
        this.openAiClient = openAiClient;
    }

    public boolean isLiveConfigured() {
        return openAiClient != null && openAiClient.isApiKeyConfigured();
    }

    public void resetFallbackTracker() {
        recentFallback.set(false);
    }

    public boolean hadRecentFallback() {
        return recentFallback.get();
    }

    @Override
    public float[] embed(String text) {
        OpenAiApiClient.EmbeddingOutcome outcome = openAiClient.embedContentWithMeta(text);
        if (outcome.fallback()) {
            recentFallback.set(true);
        }
        return outcome.vector();
    }

    public OpenAiApiClient.EmbeddingOutcome embedWithMeta(String text) {
        OpenAiApiClient.EmbeddingOutcome outcome = openAiClient.embedContentWithMeta(text);
        if (outcome.fallback()) {
            recentFallback.set(true);
        }
        return outcome;
    }

    @Override
    public float[] embed(Document document) {
        return embed(document.getText());
    }

    @Override
    public List<float[]> embed(List<String> texts) {
        List<float[]> embeddings = new ArrayList<>();
        for (String text : texts) {
            embeddings.add(embed(text));
        }
        return embeddings;
    }

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<Embedding> results = new ArrayList<>();
        List<String> instructions = request.getInstructions();
        for (int i = 0; i < instructions.size(); i++) {
            float[] vector = embed(instructions.get(i));
            results.add(new Embedding(vector, i));
        }
        return new EmbeddingResponse(results);
    }

    @Override
    public int dimensions() {
        return 1536;
    }
}

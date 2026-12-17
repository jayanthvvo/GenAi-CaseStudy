# Class: `SpringAiOpenAiEmbeddingModel`

- **Package**: `com.cityreporter.ai.rag`
- **Source File**: [`SpringAiOpenAiEmbeddingModel.java`](file:///c:/Users/jayantv/OneDrive%20-%20Capgemini/Desktop/GEN AI Casestudy/cityreporter-ai-service/src/main/java/com/cityreporter/ai/rag/SpringAiOpenAiEmbeddingModel.java)

---

## Overview

`SpringAiOpenAiEmbeddingModel` implements Spring AI's `EmbeddingModel` interface backed by `OpenAiApiClient` (`text-embedding-3-small`, `1536` dimensions).

It exposes `resetFallbackTracker()` and `hadRecentFallback()` using an `AtomicBoolean` so `CivicRagService.ingestKnowledgeBase()` knows whether any chunk fell back to mock hash vectors and avoids saving corrupted vectors to disk (`data/openai_civic_vectors.json`).

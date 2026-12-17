# Class: `CivicRagService`

- **Package**: `com.cityreporter.ai.rag`
- **Source File**: [`CivicRagService.java`](file:///c:/Users/jayantv/OneDrive%20-%20Capgemini/Desktop/GEN%20AI%20Casestudy/cityreporter-ai-service/src/main/java/com/cityreporter/ai/rag/CivicRagService.java)

---

## Overview & Purpose
`CivicRagService` retrieves official Bengaluru municipal bylaws, SLAs, spot fines, waste segregation rules, and protected lake buffer zone guidelines using **Spring AI `SimpleVectorStore`** and `SpringAiOpenAiEmbeddingModel` (`text-embedding-3-small`, `1536` dimensions).

## Runtime Architecture & Reliability Safeguards
* **Disk Vector Cache**: Resolves `civic.rag.cache-file=data/openai_civic_vectors.json` (with workspace-root fallback `cityreporter-ai-service/data/openai_civic_vectors.json`). Legacy `civic_embeddings.json` / `spring_ai_civic_vectors.json` files are not used at runtime.
* **Cache Poisoning Prevention**: Calls `embeddingModel.resetFallbackTracker()` before ingesting knowledge docs and checks `!embeddingModel.hadRecentFallback()` before saving to disk, ensuring deterministic mock hash vectors never overwrite valid `openai_civic_vectors.json` embeddings.
* **Single-Pass Live Semantic Retrieval & Lexical Fallback**: Probes embeddings or runs `vectorStore.similaritySearch(SearchRequest.builder().query(query).topK(topK).build())` without duplicate `/embeddings` HTTP calls; when OpenAI is unconfigured or falls back to hash vectors, automatically uses `lexicalSearch` + `diversifyBySource` over the parsed chunks.

# Class: `OpenAiApiClient`

- **Package**: `com.cityreporter.ai.client`
- **Source File**: [`OpenAiApiClient.java`](file:///c:/Users/jayantv/OneDrive%20-%20Capgemini/Desktop/GEN%20AI%20Casestudy/cityreporter-ai-service/src/main/java/com/cityreporter/ai/client/OpenAiApiClient.java)

---

## Overview & Capabilities

`OpenAiApiClient` replaces the legacy Gemini client and integrates directly with the **Corporate OpenAI Gateway**:
* **Base URL**: `${OPENAI_BASE_URL:https://openai.generative.engine.capgemini.com/v1}`
* **Chat Model**: `${OPENAI_MODEL:openai.gpt-4o}` (`/chat/completions` with OpenAI function-calling `tools`)
* **Embedding Model**: `${OPENAI_EMBEDDING_MODEL:text-embedding-3-small}` (`/embeddings`)
* **Auth**: `${OPENAI_API_KEY}` loaded from environment or optional `.env` via `spring.config.import` in `application.properties`.

## Reliability Safeguards
* **HTTP 200 Error Body Detection**: Inspects top-level `"error"` JSON blocks even when a proxy gateway returns HTTP `200`.
* **Finish-Reason Truncation Detection**: Rejects truncated `"finish_reason": "length"` tool responses instead of executing incomplete JSON arguments.
* **Strict Tool Argument Parsing**: Throws `IllegalArgumentException` on malformed tool argument JSON rather than silently substituting `{}`.
* **History Sanitization**: Keeps only `role`, `content`, and non-empty `tool_calls` in stored assistant turns (stripping `"refusal": null` and `"tool_calls": null`).
* **Embedding Fallback Tracking**: Returns deterministic SHA-256 fallback vectors only with `fallback = true` when the gateway is unconfigured or offline, allowing `CivicRagService` to avoid poisoning `data/openai_civic_vectors.json`.

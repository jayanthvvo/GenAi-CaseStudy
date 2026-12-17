# Package `com.cityreporter.ai.client`

## Overview
The `com.cityreporter.ai.client` package encapsulates all outbound HTTP and REST client communications initiated by the AI service. It isolates network protocols, REST API serialization/deserialization, error handling, bearer token propagation, and fail-safe mock fallback mechanisms from the core business and agent logic.

---

## Classes in this Package

| Class Name | Type | Core Responsibility |
| :--- | :--- | :--- |
| [`CityReporterBackendClient`](./CityReporterBackendClient.md) | `@Component` REST Client | Manages communication with the CityReporter Core Backend (Spring Boot running on port `8082`), including ticket creation, proximity duplicate checks, upvoting, admin analytics, staff queues, and chat turn persistence. |
| [`GeminiApiClient`](./GeminiApiClient.md) | `@Component` LLM Client | Integrates with Google Generative AI REST APIs (`gemini-2.5-flash` for multi-turn conversational content generation and `gemini-embedding-001` for vector embeddings). Includes an internal deterministic offline civic mock fallback when no API key is configured. |

---

## Outbound Architecture Flow
```mermaid
flowchart LR
    Orchestrator[Civic Orchestrators / Nodes] --> BackendClient[CityReporterBackendClient]
    Orchestrator --> GeminiClient[GeminiApiClient]

    BackendClient -->|HTTP REST Port 8082| CoreBackend[(CityReporter Backend & MySQL)]
    GeminiClient -->|HTTPS REST| GoogleGemini[Google Generative AI Gemini API]
    GeminiClient -.->|Offline Fallback| OfflineMock[Deterministic Civic Knowledge Engine]
```

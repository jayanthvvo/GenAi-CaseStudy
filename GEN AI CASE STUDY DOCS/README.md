# GEN AI CASE STUDY DOCS: Bengaluru Civic Resolution Platform (AI Service)

Welcome to the comprehensive, line-by-line documentation for the **Bengaluru Civic Resolution Platform Generative AI Service** (`cityreporter-ai-service`).

This documentation covers every package, class, method, data structure, and line of logic written across the microservice.

---

## 🏛️ System Architecture Overview

The `cityreporter-ai-service` is an enterprise Generative AI application built on **Java 21**, **Spring Boot 3.4**, **LangGraph for Java** (`langgraph4j`), and **Spring AI**. It serves as an intelligent autonomous layer between Bengaluru residents, field maintenance crews, municipal executive administrators, and city government agencies (BBMP, BESCOM, BWSSB).

```mermaid
flowchart TD
    subgraph Frontend Tier
        ResidentUI[Resident Civic Portal]
        StaffUI[Field Staff Dashboard]
        AdminUI[City Admin Console]
    end

    subgraph AI Service Tier - port 8085
        Controller[CivicAgentController]
        Orchestrator[CivicOrchestratorService]
        Guardrails[CivicGuardrailService]
        
        subgraph Multi-Agent Engine
            LangGraph[CivicLangGraphOrchestrator]
            StaffCopilot[StaffAgentService]
            AdminCopilot[AdminAgentService]
        end

        subgraph Knowledge & Spatial
            RAG[CivicRagService]
            VectorStore[(SimpleVectorStore)]
            Geocoding[GeocodingService]
            Geography[BengaluruGeography]
        end
    end

    subgraph Backend & External Services
        CoreBackend[CityReporter Backend & MySQL - port 8082]
        Gemini[Google Gemini API / Offline Mock]
        OSM[OpenStreetMap Nominatim]
    end

    ResidentUI -->|REST /api/v1/agent/chat| Controller
    StaffUI -->|REST /api/v1/agent/staff/chat| Controller
    AdminUI -->|REST /api/v1/agent/admin/chat| Controller

    Controller --> Orchestrator
    Orchestrator --> Guardrails
    Orchestrator -->|Resident Turns| LangGraph
    Orchestrator -->|Staff Turns| StaffCopilot
    Orchestrator -->|Admin Turns| AdminCopilot

    LangGraph --> Geocoding
    LangGraph --> RAG
    RAG --> VectorStore
    Geocoding --> Geography
    Geocoding --> OSM

    LangGraph --> CoreBackend
    StaffCopilot --> CoreBackend
    AdminCopilot --> CoreBackend

    LangGraph --> Gemini
    RAG --> Gemini
```

---

## 📦 Package Documentation Index

Click any package folder or class link below to navigate to its exhaustive documentation:

### 1. [`com.cityreporter.ai`](./com.cityreporter.ai/README.md)
*Root application bootstrap and runtime configuration.*
- [`CityReporterAiApplication.java`](./com.cityreporter.ai/CityReporterAiApplication.md): Main Spring Boot bootstrap and entry point.

### 2. [`com.cityreporter.ai.client`](./com.cityreporter.ai.client/README.md)
*Outbound HTTP REST clients and LLM service adapters.*
- [`CityReporterBackendClient.java`](./com.cityreporter.ai.client/CityReporterBackendClient.md): Synchronous Spring `RestClient` for communicating with the core backend (port 8082), managing ticket submissions, proximity duplicates, upvoting, staff queues, and chat turn persistence.
- [`GeminiApiClient.java`](./com.cityreporter.ai.client/GeminiApiClient.md): Google Gemini REST API client (`gemini-2.5-flash`, `gemini-embedding-001`) with deterministic offline civic mock fallback.

### 3. [`com.cityreporter.ai.config`](./com.cityreporter.ai.config/README.md)
*Spring configurations, municipal boundary definitions, and CORS filters.*
- [`AppConfig.java`](./com.cityreporter.ai.config/AppConfig.md): Spring `@Bean` definitions for custom `ObjectMapper` and timed-out `RestClient` instances.
- [`BengaluruGeography.java`](./com.cityreporter.ai.config/BengaluruGeography.md): Official BBMP boundaries, 16 protected lake water bodies, 22 landmark GPS lookups, and the Haversine spherical distance formula.
- [`CorsConfig.java`](./com.cityreporter.ai.config/CorsConfig.md): Cross-Origin Resource Sharing filter for ports 5173 and 8082.

### 4. [`com.cityreporter.ai.controller`](./com.cityreporter.ai.controller/README.md)
*REST API endpoints exposing agent capabilities to web and mobile clients.*
- [`CivicAgentController.java`](./com.cityreporter.ai.controller/CivicAgentController.md): Spring REST Controller handling health checks, role chat routes, upvoting, and session invalidation.

### 5. [`com.cityreporter.ai.dto`](./com.cityreporter.ai.dto/README.md)
*Data Transfer Objects (DTOs) standardizing API contracts.*
- [`ChatRequestDto.java`](./com.cityreporter.ai.dto/ChatRequestDto.md): Inbound message payload with session ID, auth token, GPS coordinates, and persona.
- [`ChatResponseDto.java`](./com.cityreporter.ai.dto/ChatResponseDto.md): Outbound reply payload with draft state, duplicate candidates, tracking ID, citations, and latency metrics.
- [`IssueDraftDto.java`](./com.cityreporter.ai.dto/IssueDraftDto.md): Serializable in-progress complaint draft model.
- [`UpvoteRequestDto.java`](./com.cityreporter.ai.dto/UpvoteRequestDto.md): Request payload for upvoting nearby duplicate tickets.

### 6. [`com.cityreporter.ai.graph`](./com.cityreporter.ai.graph/README.md)
*Multi-Agent StateGraph powered by LangGraph for Java (`langgraph4j`).*
- [`CivicGraphState.java`](./com.cityreporter.ai.graph/CivicGraphState.md): LangGraph `AgentState` implementation managing state keys, diagnostics, and routing nodes.
- [`CivicLangGraphOrchestrator.java`](./com.cityreporter.ai.graph/CivicLangGraphOrchestrator.md): 10-node compiled StateGraph managing supervisor routing, 4 domain specialists, geocoding validation, duplicate interception, review confirmation, dispatch, and policy RAG.

### 7. [`com.cityreporter.ai.guardrails`](./com.cityreporter.ai.guardrails/README.md)
*Security, prompt injection protection, and municipal domain boundaries.*
- [`CivicGuardrailService.java`](./com.cityreporter.ai.guardrails/CivicGuardrailService.md): Precompiled regex security filters, municipal relevance scoring, and context-aware sub-agent pass-through.

### 8. [`com.cityreporter.ai.rag`](./com.cityreporter.ai.rag/README.md)
*Retrieval-Augmented Generation (RAG) using Spring AI.*
- [`CivicRagService.java`](./com.cityreporter.ai.rag/CivicRagService.md): Spring AI `SimpleVectorStore` document chunking, metadata extraction, cosine similarity retrieval, and disk cache persistence.
- [`SpringAiGeminiEmbeddingModel.java`](./com.cityreporter.ai.rag/SpringAiGeminiEmbeddingModel.md): Spring AI `EmbeddingModel` implementation backed by Google Gemini.

### 9. [`com.cityreporter.ai.service`](./com.cityreporter.ai.service/README.md)
*Business logic, role copilots, and reverse geocoding.*
- [`CivicOrchestratorService.java`](./com.cityreporter.ai.service/CivicOrchestratorService.md): Gateway routing citizen turns to LangGraph and technician/administrator turns to dedicated copilots.
- [`AdminAgentService.java`](./com.cityreporter.ai.service/AdminAgentService.md): Executive operations copilot for city KPI dashboards, SLA auditing, triage queues, staff directory, and natural-language ticket reassignment.
- [`StaffAgentService.java`](./com.cityreporter.ai.service/StaffAgentService.md): Field operations copilot for work orders, ticket claiming, status progression (`IN_PROGRESS`, `ON_HOLD`, `RESOLVED`), and engineering SOPs.
- [`GeocodingService.java`](./com.cityreporter.ai.service/GeocodingService.md): Two-tier hybrid reverse geocoding (OpenStreetMap Nominatim + Haversine landmark proximity fallback).

### 10. [`com.cityreporter.ai.state`](./com.cityreporter.ai.state/README.md)
*Conversational session and message state models.*
- [`CivicAgentState.java`](./com.cityreporter.ai.state/CivicAgentState.md): Multi-turn session state container with message records and tool traces.

---

## 📊 Summary of Source Files

| # | Package | Source File | Lines of Code | Documentation |
| :-: | :--- | :--- | :-: | :--- |
| 1 | `com.cityreporter.ai` | `CityReporterAiApplication.java` | 12 | [Documentation](./com.cityreporter.ai/CityReporterAiApplication.md) |
| 2 | `com.cityreporter.ai.client` | `CityReporterBackendClient.java` | 449 | [Documentation](./com.cityreporter.ai.client/CityReporterBackendClient.md) |
| 3 | `com.cityreporter.ai.client` | `GeminiApiClient.java` | 208 | [Documentation](./com.cityreporter.ai.client/GeminiApiClient.md) |
| 4 | `com.cityreporter.ai.config` | `AppConfig.java` | 46 | [Documentation](./com.cityreporter.ai.config/AppConfig.md) |
| 5 | `com.cityreporter.ai.config` | `BengaluruGeography.java` | 110 | [Documentation](./com.cityreporter.ai.config/BengaluruGeography.md) |
| 6 | `com.cityreporter.ai.config` | `CorsConfig.java` | 26 | [Documentation](./com.cityreporter.ai.config/CorsConfig.md) |
| 7 | `com.cityreporter.ai.controller` | `CivicAgentController.java` | 91 | [Documentation](./com.cityreporter.ai.controller/CivicAgentController.md) |
| 8 | `com.cityreporter.ai.dto` | `ChatRequestDto.java` | 91 | [Documentation](./com.cityreporter.ai.dto/ChatRequestDto.md) |
| 9 | `com.cityreporter.ai.dto` | `ChatResponseDto.java` | 111 | [Documentation](./com.cityreporter.ai.dto/ChatResponseDto.md) |
| 10 | `com.cityreporter.ai.dto` | `IssueDraftDto.java` | 86 | [Documentation](./com.cityreporter.ai.dto/IssueDraftDto.md) |
| 11 | `com.cityreporter.ai.dto` | `UpvoteRequestDto.java` | 32 | [Documentation](./com.cityreporter.ai.dto/UpvoteRequestDto.md) |
| 12 | `com.cityreporter.ai.graph` | `CivicGraphState.java` | 240 | [Documentation](./com.cityreporter.ai.graph/CivicGraphState.md) |
| 13 | `com.cityreporter.ai.graph` | `CivicLangGraphOrchestrator.java` | 914 | [Documentation](./com.cityreporter.ai.graph/CivicLangGraphOrchestrator.md) |
| 14 | `com.cityreporter.ai.guardrails` | `CivicGuardrailService.java` | 155 | [Documentation](./com.cityreporter.ai.guardrails/CivicGuardrailService.md) |
| 15 | `com.cityreporter.ai.rag` | `CivicRagService.java` | 256 | [Documentation](./com.cityreporter.ai.rag/CivicRagService.md) |
| 16 | `com.cityreporter.ai.rag` | `SpringAiGeminiEmbeddingModel.java` | 60 | [Documentation](./com.cityreporter.ai.rag/SpringAiGeminiEmbeddingModel.md) |
| 17 | `com.cityreporter.ai.service` | `AdminAgentService.java` | 320 | [Documentation](./com.cityreporter.ai.service/AdminAgentService.md) |
| 18 | `com.cityreporter.ai.service` | `CivicOrchestratorService.java` | 87 | [Documentation](./com.cityreporter.ai.service/CivicOrchestratorService.md) |
| 19 | `com.cityreporter.ai.service` | `GeocodingService.java` | 88 | [Documentation](./com.cityreporter.ai.service/GeocodingService.md) |
| 20 | `com.cityreporter.ai.service` | `StaffAgentService.java` | 278 | [Documentation](./com.cityreporter.ai.service/StaffAgentService.md) |
| 21 | `com.cityreporter.ai.state` | `CivicAgentState.java` | 108 | [Documentation](./com.cityreporter.ai.state/CivicAgentState.md) |
| **Total** | **10 Packages** | **21 Java Files** | **3,768 Lines** | **100% Documented** |

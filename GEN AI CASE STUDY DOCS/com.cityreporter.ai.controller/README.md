# Package `com.cityreporter.ai.controller`

## Overview
The `com.cityreporter.ai.controller` package exposes the REST endpoints through which frontend clients (citizens, field engineers, administrators) interact with the AI service. It handles inbound JSON payloads, payload validation using Jakarta Bean Validation (`@Valid`), session management, and HTTP response serialization.

---

## Classes in this Package

| Class Name | Type | Core Responsibility |
| :--- | :--- | :--- |
| [`CivicAgentController`](./CivicAgentController.md) | `@RestController` | Exposes health checks (`/health`), role-specific chat routes (`/api/v1/agent/chat`, `/api/v1/agent/resident/chat`, `/api/v1/agent/staff/chat`, `/api/v1/agent/admin/chat`), proximity upvoting (`/api/v1/agent/upvote`), and session invalidation (`/api/v1/agent/session/{sessionId}`). |

---

## Endpoint Architecture Flow
```mermaid
flowchart TD
    Client[Frontend Client / Mobile App] --> Controller[CivicAgentController]

    Controller -->|GET /health| HealthCheck[Health Status & BBMP Bounds]
    Controller -->|POST /api/v1/agent/chat| Orchestrator[CivicOrchestratorService.processChatTurn]
    Controller -->|POST /api/v1/agent/resident/chat| Resident[CivicOrchestratorService.processResidentTurn]
    Controller -->|POST /api/v1/agent/staff/chat| Staff[CivicOrchestratorService.processStaffTurn]
    Controller -->|POST /api/v1/agent/admin/chat| Admin[CivicOrchestratorService.processAdminTurn]
    Controller -->|POST /api/v1/agent/upvote| Upvote[BackendClient.toggleUpvote]
    Controller -->|DELETE /api/v1/agent/session/{id}| ClearSession[CivicOrchestratorService.clearSession]
```

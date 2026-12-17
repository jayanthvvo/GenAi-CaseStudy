# Package `com.cityreporter.ai.service`

## Overview
The `com.cityreporter.ai.service` package contains the core business and copilot services of the AI layer. It routes user requests by persona, runs executive admin operations, executes field staff task workflows, and provides geographic reverse-geocoding resolution.

---

## Classes in this Package

| Class Name | Type | Core Responsibility |
| :--- | :--- | :--- |
| [`CivicOrchestratorService`](./CivicOrchestratorService.md) | `@Service` Gateway | Acts as the central traffic director. Analyzes user role, persona parameter, and prompt keywords to route turns to either `CivicLangGraphOrchestrator`, `StaffAgentService`, or `AdminAgentService`. |
| [`AdminAgentService`](./AdminAgentService.md) | `@Service` Executive Copilot | Powers the City Administrator Copilot. Provides citywide KPI dashboards, SLA breach tracking, unassigned triage lists, municipal staff directory inspection, and natural-language ticket reassignment. |
| [`StaffAgentService`](./StaffAgentService.md) | `@Service` Field Copilot | Powers the Municipal Field Officer Copilot. Supports ticket self-claiming, status updates (`IN_PROGRESS`, `ON_HOLD`, `RESOLVED`), department work queue inspection, and engineering SOP guidance. |
| [`GeocodingService`](./GeocodingService.md) | `@Service` Spatial Service | Translates GPS decimal coordinates into human-readable Bengaluru addresses using live OpenStreetMap (Nominatim) with seamless geodesic proximity fallback to 22 predefined Bengaluru landmarks. |

---

## Service Architecture & Routing Flow
```mermaid
flowchart TD
    Request[Inbound Chat Request] --> Orchestrator[CivicOrchestratorService.processChatTurn]

    Orchestrator -->|Resident Persona / Public User| LangGraph[CivicLangGraphOrchestrator (StateGraph)]
    Orchestrator -->|Staff Persona / ROLE_STAFF Operations| StaffService[StaffAgentService (Field Copilot)]
    Orchestrator -->|Admin Persona / ROLE_ADMIN Operations| AdminService[AdminAgentService (Executive Copilot)]

    LangGraph --> Geocoding[GeocodingService]
    StaffService --> BackendClient[CityReporterBackendClient]
    AdminService --> BackendClient
```

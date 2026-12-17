# Class: `CivicOrchestratorService`

- **Package**: `com.cityreporter.ai.service`
- **Source File**: [`CivicOrchestratorService.java`](file:///c:/Users/jayantv/OneDrive%20-%20Capgemini/Desktop/GEN%20AI%20Casestudy/cityreporter-ai-service/src/main/java/com/cityreporter/ai/service/CivicOrchestratorService.java)

---

## Overview & Role Routing

`CivicOrchestratorService` delegates conversational turns after `CivicAgentController` verifies the caller's JWT and role permissions:
* `processResidentTurn(...)` -> `CivicLangGraphOrchestrator`
* `processStaffTurn(...)` -> `StaffAgentService`
* `processAdminTurn(...)` -> `AdminAgentService`
* `processChatTurn(...)` -> Routes by explicit verified `persona` (`STAFF`, `ADMIN`, `RESIDENT`) or fallback verified JWT `userRole` (`ROLE_STAFF`, `ROLE_ADMIN`) with **zero keyword heuristics**.
* `isSessionOwnedBy(sessionId, userId)` & `clearSession(sessionId)`: Enforces session prefix and registry ownership checks across Resident, Staff, and Admin session stores.

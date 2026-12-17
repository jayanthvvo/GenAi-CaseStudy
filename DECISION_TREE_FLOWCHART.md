# Bengaluru Civic AI Assistant — LangGraph ReAct & Tool Architecture

This document describes the live **LangGraph for Java (`org.bsc.langgraph4j` 1.9.6)** pure LLM + Tool ReAct architecture implemented across **Resident**, **Staff**, and **Admin** copilots in `cityreporter-ai-service` (port `8000`), integrated with **Corporate OpenAI (`openai.gpt-4o`)** and **CityReporter-MCP-Server** (port `8085`).

---

## 1. Global Multi-Agent Architecture

Zero keyword routing and zero hardcoded regex intent trees exist in the copilot layer (`CivicLangGraphOrchestrator`, `StaffAgentService`, `AdminAgentService`). All three personas share `LangGraphReactEngine`, a **2-node compiled `StateGraph`** running a bounded ReAct tool-calling loop (maximum `10` tool execution cycles per turn):

```mermaid
flowchart TD
    UI[React Frontend Copilot<br/>Port 5173] -->|POST /api/v1/agent/*/chat + Verified JWT| Ctrl[CivicAgentController<br/>JWT Signature + Role + Session Gate]

    Ctrl -->|RESIDENT| Cit[CivicLangGraphOrchestrator]
    Ctrl -->|STAFF| Stf[StaffAgentService]
    Ctrl -->|ADMIN| Adm[AdminAgentService]

    subgraph LangGraphReactEngine["LangGraph4j Compiled StateGraph (Max 10 Tool Cycles)"]
        START([START]) --> Reason["agent_reason<br/>(Corporate OpenAI GPT-4o + Tools)"]
        Reason -- "function_calls present" --> Exec["tool_executor<br/>(Goal Gate + Tool Handler)"]
        Exec --> Reason
        Reason -- "final assistant reply / max cycles" --> END_NODE([END])
    end

    Cit --> LangGraphReactEngine
    Stf --> LangGraphReactEngine
    Adm --> LangGraphReactEngine

    Exec -->|MCP Enabled| MCP[CityReporter-MCP-Server<br/>Port 8085 + McpJwtVerifier]
    Exec -->|MCP Disabled / Direct REST| Backend[CityReporter-Backend<br/>Port 8082 + MySQL]
    MCP --> Backend
    Exec --> RAG["CivicRagService<br/>(Spring AI SimpleVectorStore, topK=4)"]
```

---

## 2. Goal Locking & Programmatic Enforcement (`AgentSessionContext` + `LangGraphReactEngine`)

Every session maintains a strict finite goal lifecycle (`GoalStatus`): `NONE` -> `IN_PROGRESS` -> `ACHIEVED`.

```mermaid
flowchart TD
    Turn([User Turn Enters]) --> Prep[prepareForNewUserTurn:<br/>Reset state only if previous goal was ACHIEVED]
    Prep --> Reason[agent_reason invokes LLM]

    Reason --> ToolCall{LLM calls a tool}
    ToolCall -->|Domain tool while goalStatus == NONE| Gate["Programmatic Gate:<br/>Return GOAL_NOT_SET error"]
    Gate --> Reason

    ToolCall -->|set_active_goal while goalStatus == IN_PROGRESS| Locked["Goal Lock Guard:<br/>Return GOAL_LOCKED until active goal finishes or is cancelled"]
    Locked --> Reason

    ToolCall -->|Domain tool while goalStatus == IN_PROGRESS| Execute[Execute Domain / MCP / RAG Tool]
    Execute --> Reason

    ToolCall -->|mark_goal_achieved| CompGuard{"Citizen open draft<br/>still unsubmitted?"}
    CompGuard -- "Yes" --> NotDone["Reject: GOAL_NOT_YET_ACHIEVED"]
    NotDone --> Reason
    CompGuard -- "No / Non-Citizen" --> Achieved["GoalStatus = ACHIEVED"] --> Reason

    ToolCall -->|cancel_active_goal| Cancel["Only on explicit user cancellation:<br/>Reset draft (if citizen) & GoalStatus = NONE"]
    Cancel --> Reason
```

### Key Safeguards
1. **Programmatic `GOAL_NOT_SET` Gate**: Domain tools (`set_issue_draft`, `submit_civic_complaint`, `update_ticket_status`, `reassign_ticket`, etc.) are blocked by `LangGraphReactEngine` if the model tries to skip `set_active_goal` (exempt tools: `set_active_goal`, `mark_goal_achieved`, `cancel_active_goal`, `get_user_profile`).
2. **Phantom Draft Protection**: Request GPS metadata (`requestLat`, `requestLon`, `requestAddressText`) is kept separate from `session.draft` until `resolve_and_validate_location` runs, ensuring general SLA/report queries with background browser GPS never deadlock goal completion.
3. **Explicit Cancellation (`cancel_active_goal`)**: Allows users to cleanly abandon an unsubmitted draft or locked task without leaving the session permanently stuck in `IN_PROGRESS`.
4. **Mid-Turn Failure Resilience**: `rollbackContents` truncates turn history only if zero tools executed; if mutating tools already ran earlier in the same turn, tool records stay in context with a continuation notice.

---

## 3. Persona Tool Inventories

### Citizen Orchestrator (`CivicLangGraphOrchestrator`)
* `set_active_goal`, `mark_goal_achieved`, `cancel_active_goal`, `get_user_profile`
* `get_categories`: Lists backend civic categories (`1=ROADS_POTHOLE`, `2=ELEC_LIGHT`, `3=SANI_GARBAGE`, `4=WATER_DRAIN`, `5=ROADS_SIDEWALK`).
* `resolve_and_validate_location`: Uses OpenStreetMap Nominatim + `BengaluruGeography` landmark fallback; validates Bengaluru BBMP bounds (`lat [12.75, 13.20]`, `lon [77.40, 77.85]`) and 16 NGT protected lake water bodies (`WATER_BODY_INCOMPATIBLE` for road/electrical complaints).
* `set_issue_draft`: Updates title, description, category metadata (checked against water bodies before mutation), and priority.
* `check_nearby_duplicates`: Queries existing active issues within radius (default `300.0` meters in AI copilot, strict positive radius validation, non-silent errors).
* `prepare_confirmation_card`: Enforces minimum title (`>=5` chars if provided), description (`>=10` chars), valid Bengaluru non-lake location, duplicate check completed, and uploaded photo evidence (`requires_photo = true` when missing).
* `submit_civic_complaint`: Dispatches verified draft via MCP `submit_civic_complaint` (or REST fallback) and persists audit turn to `/api/v1/chat/turn`.
* `upvote_existing_issue`: Toggles upvote on a duplicate issue via MCP/REST and propagates actual `hasUserUpvoted` state.
* `get_my_reported_issues`: Lists the authenticated user's reported tickets.
* `search_civic_knowledge`: Queries `CivicRagService` (`SimpleVectorStore` using `text-embedding-3-small`, `topK = 4`, returning source citations).

### Field Staff Copilot (`StaffAgentService`)
* `get_my_tasks`, `get_department_queue`, `get_overdue_tasks`
* `claim_ticket`: Claims an unassigned ticket inside the technician's own department.
* `update_ticket_status`: Transitions assigned tickets cleanly to `IN_PROGRESS`, `ON_HOLD` (reason note required), or `RESOLVED` (requires `>=10` char `resolution_notes` + verified `before_image_key` and `after_image_key`; no synthetic dummy proofs).
* `read_repair_sop`, `search_civic_knowledge`: Reads MCP repair SOP resources and RAG SLA guidelines.

### Admin Executive Copilot (`AdminAgentService`)
* `get_city_analytics`: Citywide counts, resolution rate, and department SLA metrics.
* `get_overdue_sla_breaches`, `get_unassigned_triage`, `get_open_issues`, `get_issues_by_status` (`REPORTED`, `UNDER_REVIEW`, `ASSIGNED`, `IN_PROGRESS`, `ON_HOLD`, `RESOLVED`, `CLOSED`, `REJECTED`).
* `get_staff_directory`, `get_departments`
* `reassign_ticket`: Assigns a ticket to a required `department_id` and optional `staff_id` (MCP/Backend atomic assignment).

---

## 4. Security & State-Machine Defense-in-Depth

1. **Cryptographic JWT Verification Across Services**: `CityReporter-Backend`, `cityreporter-ai-service` (`JwtTokenVerifier`), and `CityReporter-MCP-Server` (`McpJwtVerifier`) all validate HMAC JWT signatures, expiration, roles (`ROLE_RESIDENT`, `ROLE_STAFF`, `ROLE_ADMIN`), and user claims rather than trusting client-supplied JSON roles/emails.
2. **Backend Access & IDOR Hardening**: `/api/v1/auth/me`, `/api/v1/media/download/**`, `/api/v1/chat/**`, and `/api/v1/agent/**` require authentication, enforce session/user ownership on chat history, verify magic bytes + path containment on media files, hash refresh tokens with non-rolling-back reuse revocation, and validate `sortBy` allowlists.
3. **Backend State Machine (`IssueStateMachineService`)**: Enforces `ADMIN`-only guards on `UNDER_REVIEW` and `ASSIGNED`, same-department checks on staff claims, proof persistence on `RESOLVED` and `REOPENED` (`REOPEN_EVIDENCE`), and immutability of terminal (`RESOLVED`, `CLOSED`, `REJECTED`) issues.

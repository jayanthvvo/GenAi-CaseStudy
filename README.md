# Bengaluru CityReporter — Agentic Municipal Civic System

An enterprise civic issue reporting and municipal dispatch platform for Bengaluru (BBMP, BESCOM, BWSSB), powered by **LangGraph for Java (`org.bsc.langgraph4j` 1.9.6)**, **Corporate OpenAI (`openai.gpt-4o`, `text-embedding-3-small`)**, **Spring AI (`SimpleVectorStore`)**, **Model Context Protocol (MCP)**, **Spring Boot 4.1.x (Java 17)**, and **React 18 + Vite + TailwindCSS**.

---

## Architecture & ReAct Agent Documentation

For complete state-graph diagrams, goal-locking lifecycle, and tool-calling flows across Resident, Staff, and Admin copilots, refer to:

- [`DECISION_TREE_FLOWCHART.md`](file:///c:/Users/jayantv/OneDrive%20-%20Capgemini/Desktop/GEN%20AI%20Casestudy/DECISION_TREE_FLOWCHART.md)
- [`GEN AI CASE STUDY DOCS/README.md`](file:///c:/Users/jayantv/OneDrive%20-%20Capgemini/Desktop/GEN%20AI%20Casestudy/GEN%20AI%20CASE%20STUDY%20DOCS/README.md)

---

## System Architecture Overview

```
+-------------------------------------------------------------------+
|                        React 18 Frontend                          |
|            (Vite, TailwindCSS, Leaflet, Lucide Icons)             |
|                          Port: 5173                               |
+-------------------------------+-----------------------------------+
                                | HTTP / JSON + JWT Bearer Auth
        +-----------------------+-----------------------+
        v                                               v
+-------------------------------+       +-------------------------------+
|     CityReporter-Backend      |       |   cityreporter-ai-service     |
|   (Spring Boot, MySQL JPA,    |<------+  (LangGraph ReAct Engine +    |
|     JWT, Media, FSM, Admin)   |       |   OpenAI + Spring AI RAG)     |
|          Port: 8082           |       |          Port: 8000           |
+---------------+---------------+       +---------------+---------------+
                ^                                       |
                | Authenticated REST                    | MCP JSON-RPC 2.0
                |                                       v
        +-------+---------------------------------------+---------------+
        |                   CityReporter-MCP-Server                     |
        |     (ResidentCivicTools, FieldStaffTools, ExecutiveAdminTools |
        |             + Municipal SOP MCP Resources)                    |
        |                          Port: 8085                           |
        +---------------------------------------------------------------+
```

1. **`CityReporter-Backend/`** (Port `8082`): Core Spring Boot 4 backend managing MySQL/H2 persistence, citizen registration & HS512/HS256 JWT authentication, refresh-token rotation with reuse detection, safe media upload/download, Haversine duplicate detection, strict issue lifecycle state machine (`IssueStateMachineService`), and admin analytics.
2. **`cityreporter-ai-service/`** (Port `8000`): AI Orchestration service powered by **Corporate OpenAI (`https://openai.generative.engine.capgemini.com/v1`)** and **LangGraph4j**. All three personas (`RESIDENT`, `STAFF`, `ADMIN`) execute inside a pure LLM + Tool **2-node ReAct `StateGraph`** (`agent_reason` <-> `tool_executor`) with strict goal locking (`NONE -> IN_PROGRESS -> ACHIEVED`), programmatic `GOAL_NOT_SET` / `GOAL_LOCKED` / `cancel_active_goal` enforcement, cryptographic JWT & session ownership verification, Nominatim/Haversine geocoding, and Spring AI vector search (`data/openai_civic_vectors.json`).
3. **`CityReporter-MCP-Server/`** (Port `8085`): Dedicated Model Context Protocol server exposing JSON-RPC 2.0 (`/mcp`) and REST tool wrappers for Citizen, Staff, and Admin operations with local JWT signature/role validation and required-argument checking before calling `CityReporter-Backend`.
4. **`frontend/`** (Port `5173`): React 18 SPA featuring authenticated landing/login gates, interactive Bengaluru issue map, role-specific dashboards, authenticated evidence image loading, and minimalistic right-side AI Copilots.

---

## Official RAG Policy Documents

The vector knowledge base in `cityreporter-ai-service/src/main/resources/knowledge/` contains the official Bengaluru municipal regulatory documents (`1536`-dimension OpenAI embeddings via `text-embedding-3-small`):
* `bbmp_citizen_charter_and_slas.md`: Resolution timelines for road craters, footpath damage, and blackspots.
* `bbmp_solid_waste_and_sanitation.md`: Segregation bylaws, littering fines, and C&D debris protocols.
* `bengaluru_lakes_and_buffer_zones.md`: NGT lake buffer zone geofences and protected water-body rules.
* `bescom_electrical_safety_and_streetlights.md`: Streetlight outage SLAs, pole stencil identification, and electrical hazards.
* `bwssb_water_and_drainage_guidelines.md`: Water trunk feeder bursts, open manhole safety, and drainage repair SLAs.

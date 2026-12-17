# Package `com.cityreporter.ai.graph`

## Overview
The `com.cityreporter.ai.graph` package houses the multi-agent graph architecture powered by **LangGraph for Java** (`org.bsc.langgraph4j`). It models conversational issue triage, specialized diagnostic interviews, geocoding validation, duplicate interception, review confirmation, dispatch, and policy RAG as a directed acyclic graph (DAG) of asynchronous nodes and conditional edges.

---

## Classes in this Package

| Class Name | Type | Core Responsibility |
| :--- | :--- | :--- |
| [`CivicGraphState`](./CivicGraphState.md) | `AgentState` Implementation | Extends LangGraph's `AgentState` to store multi-turn conversational properties, user session tokens, active agent indicators, domain diagnostics, and lifecycle flags. |
| [`CivicLangGraphOrchestrator`](./CivicLangGraphOrchestrator.md) | `@Service` Orchestrator | Builds, compiles, and executes the 10-node StateGraph (`supervisor_router`, 4 domain specialists, `geocoding_node`, `duplicate_node`, `confirmation_node`, `dispatch_node`, `civic_rag_node`). |

---

## Complete LangGraph Node & Edge Topology
```mermaid
flowchart TD
    START([START]) --> supervisor_router[supervisor_router]

    supervisor_router -->|ROADS| roads_specialist[roads_specialist]
    supervisor_router -->|ELECTRICAL| electrical_specialist[electrical_specialist]
    supervisor_router -->|SANITATION| sanitation_specialist[sanitation_specialist]
    supervisor_router -->|WATER| water_specialist[water_specialist]
    supervisor_router -->|GEOCODE| geocoding_node[geocoding_node]
    supervisor_router -->|DUPLICATE| duplicate_node[duplicate_node]
    supervisor_router -->|CONFIRM| confirmation_node[confirmation_node]
    supervisor_router -->|DISPATCH| dispatch_node[dispatch_node]
    supervisor_router -->|RAG| civic_rag_node[civic_rag_node]
    supervisor_router -->|END| END([END])

    roads_specialist --> END
    electrical_specialist --> END
    sanitation_specialist --> END
    water_specialist --> END

    geocoding_node --> duplicate_node
    duplicate_node --> confirmation_node
    confirmation_node --> END
    dispatch_node --> END
    civic_rag_node --> END
```

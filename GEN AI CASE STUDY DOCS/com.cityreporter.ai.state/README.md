# Package `com.cityreporter.ai.state`

## Overview
The `com.cityreporter.ai.state` package contains conversational state representations and message record models used for multi-turn chat sessions across the AI service.

---

## Classes in this Package

| Class Name | Type | Core Responsibility |
| :--- | :--- | :--- |
| [`CivicAgentState`](./CivicAgentState.md) | State Model | Encapsulates the conversation history, messages record list, active agent tag, in-progress issue draft, nearby duplicate candidates, tool execution traces, citations, and user metadata. |

---

## State Model Diagram
```mermaid
classDiagram
    class CivicAgentState {
        +String sessionId
        +List~Message~ messages
        +String activeAgent
        +IssueDraftDto draft
        +boolean isLocationResolved
        +boolean isDuplicateChecked
        +boolean areDiagnosticsSatisfied
        +boolean isPhotoAttached
        +boolean isUserConfirmed
        +List~Map~ nearbyCandidates
        +List~String~ toolsCalled
        +List~Map~ citations
        +String trackingNumber
        +Integer createdIssueId
        +String errorMessage
        +String authToken
        +String userName
        +String userEmail
        +String userRole
        +recordTool(String)
        +addMessage(String, String)
    }

    class Message {
        +String role
        +String content
    }

    CivicAgentState *-- Message : contains list of
```

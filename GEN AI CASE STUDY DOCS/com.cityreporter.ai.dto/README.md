# Package `com.cityreporter.ai.dto`

## Overview
The `com.cityreporter.ai.dto` package defines the Data Transfer Objects (DTOs) that standardize data serialization and deserialization across HTTP REST boundaries. These objects decouple internal domain entities and LangGraph agent states from API contracts, support flexible snake_case and camelCase serialization through Jackson annotations, and enforce input validation using Jakarta constraints.

---

## Classes in this Package

| Class Name | Type | Core Responsibility |
| :--- | :--- | :--- |
| [`ChatRequestDto`](./ChatRequestDto.md) | Request DTO | Encapsulates citizen/staff inbound messages, session IDs, authentication tokens, GPS coordinates, attachments, and user metadata. |
| [`ChatResponseDto`](./ChatResponseDto.md) | Response DTO | Encapsulates the agent's textual response, active agent tag, in-progress issue draft, nearby duplicate candidates, citations, and execution latency metrics. |
| [`IssueDraftDto`](./IssueDraftDto.md) | State/Transfer DTO | Represents the conversational complaint draft being collaboratively refined across LangGraph nodes (category, priority, coordinates, address, and domain diagnostics). |
| [`UpvoteRequestDto`](./UpvoteRequestDto.md) | Request DTO | Carries the payload required to upvote an existing municipal ticket instead of creating a duplicate report. |

---

## DTO Data Model Diagram
```mermaid
classDiagram
    class ChatRequestDto {
        +String message
        +String sessionId
        +String authToken
        +Double latitude
        +Double longitude
        +String addressText
        +List~String~ attachmentKeys
        +String userName
        +String userEmail
        +String userRole
        +String persona
        +List~Map~ recentMessages
    }

    class ChatResponseDto {
        +String sessionId
        +String replyText
        +String activeAgent
        +String persona
        +IssueDraftDto draft
        +List~Map~ nearbyCandidates
        +String trackingNumber
        +Integer createdIssueId
        +boolean isComplete
        +boolean requiresPhoto
        +boolean requiresConfirmation
        +List~String~ toolsCalled
        +List~Map~ citations
        +Map~String, Integer~ tokenMetrics
    }

    class IssueDraftDto {
        +Integer categoryId
        +String categoryCode
        +String categoryName
        +String departmentCode
        +String title
        +String description
        +String addressText
        +Double latitude
        +Double longitude
        +String priority
        +List~String~ attachmentKeys
        +Map~String, Object~ domainDiagnostics
    }

    class UpvoteRequestDto {
        +String sessionId
        +Integer issueId
        +String authToken
    }

    ChatResponseDto --> IssueDraftDto : contains
```

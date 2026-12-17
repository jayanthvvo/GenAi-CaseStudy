# Class: `ChatResponseDto`

- **Package**: `com.cityreporter.ai.dto`
- **Source File**: [`ChatResponseDto.java`](file:///c:/Users/jayantv/OneDrive%20-%20Capgemini/Desktop/GEN%20AI%20Casestudy/cityreporter-ai-service/src/main/java/com/cityreporter/ai/dto/ChatResponseDto.java)

---

## 1. Class Overview & Purpose
`ChatResponseDto` is the comprehensive output contract returned by the AI service to the frontend. It packages:
1. The assistant's markdown-formatted conversational reply (`reply_text`).
2. Current agent state and active specialized node identifier (`active_agent`).
3. The latest state of the complaint draft (`draft`).
4. Duplicate candidates intercepted in the configured proximity radius (`nearby_candidates`, default `300.0`m in AI copilot).
5. Lifecycle flags (`is_complete`, `requires_confirmation`, `requires_photo`).
6. Official ticket tracking metadata (`tracking_number`, `created_issue_id`).
7. Grounded citations from official municipal documents (`citations`).
8. Execution performance metrics (`token_metrics`).

---

## 2. Line-by-Line Code Breakdown

```java
1: package com.cityreporter.ai.dto;
2: 
3: import com.fasterxml.jackson.annotation.JsonAlias;
4: import com.fasterxml.jackson.annotation.JsonProperty;
5: 
6: import java.util.*;
7: 
8: public class ChatResponseDto {
```
- **Lines 1-8**: Declares package and imports Jackson serialization annotations.

```java
10:     @JsonProperty("session_id")
11:     @JsonAlias("sessionId")
12:     private String sessionId;
13: 
14:     @JsonProperty("reply_text")
15:     @JsonAlias("replyText")
16:     private String replyText;
```
- **Lines 10-16**: `sessionId` maintains conversation context; `replyText` contains the assistant's formatted markdown output rendered by the UI.

```java
18:     @JsonProperty("active_agent")
19:     @JsonAlias("activeAgent")
20:     private String activeAgent = "ORCHESTRATOR";
21: 
22:     @JsonProperty("persona")
23:     private String persona = "RESIDENT";
```
- **Lines 18-23**: `activeAgent`: Displays which specialized sub-agent or LangGraph node produced the turn (e.g., `ROADS_AGENT`, `ELECTRICAL_AGENT`, `CONFIRMATION_NODE`, `DISPATCH_NODE`). `persona`: Current active persona mode (`RESIDENT`, `STAFF`, `ADMIN`).

```java
25:     private IssueDraftDto draft = new IssueDraftDto();
```
- **Line 25**: `draft`: Embedded DTO capturing the active complaint's fields.

```java
27:     @JsonProperty("nearby_candidates")
28:     @JsonAlias("nearbyCandidates")
29:     private List<Map<String, Object>> nearbyCandidates = new ArrayList<>();
```
- **Lines 27-29**: `nearbyCandidates`: List of existing tickets found within 100 meters, prompting the user with an "Upvote Existing Ticket" card.

```java
31:     @JsonProperty("tracking_number")
32:     @JsonAlias("trackingNumber")
33:     private String trackingNumber;
34: 
35:     @JsonProperty("created_issue_id")
36:     @JsonAlias("createdIssueId")
37:     private Integer createdIssueId;
```
- **Lines 31-37**: Tracking metadata populated upon successful dispatch (e.g. `ISS-2026-78047`).

```java
39:     @JsonProperty("is_complete")
40:     @JsonAlias("isComplete")
41:     private boolean isComplete = false;
42: 
43:     @JsonProperty("requires_photo")
44:     @JsonAlias("requiresPhoto")
45:     private boolean requiresPhoto = false;
46: 
47:     @JsonProperty("requires_confirmation")
48:     @JsonAlias("requiresConfirmation")
49:     private boolean requiresConfirmation = false;
```
- **Lines 39-49**:
  - `isComplete`: True if the complaint was successfully written to the database.
  - `requiresPhoto`: True if the active category mandates photographic evidence.
  - `requiresConfirmation`: True when the user is presented with the confirmation summary card and interactive action buttons ("Confirm & Submit", "Change Location", "Edit").

```java
51:     @JsonProperty("tools_called")
52:     @JsonAlias("toolsCalled")
53:     private List<String> toolsCalled = new ArrayList<>();
54: 
55:     private List<Map<String, String>> citations = new ArrayList<>();
56: 
57:     @JsonProperty("token_metrics")
58:     @JsonAlias("tokenMetrics")
59:     private Map<String, Integer> tokenMetrics = new HashMap<>();
60: 
61:     @JsonProperty("error_message")
62:     @JsonAlias("errorMessage")
63:     private String errorMessage;
```
- **Lines 51-63**: Audit and telemetry metadata:
  - `toolsCalled`: Records every ReAct lifecycle / MCP / REST / RAG tool invoked during the turn.
  - `citations`: Verified municipal document references cited via `search_civic_knowledge`.
  - `tokenMetrics`: OpenAI token consumption metrics (`prompt_tokens`, `completion_tokens`, `total_tokens`).
  - `errorMessage`: Diagnostic error string if an API, auth, or runtime failure occurred.

```java
65:     public ChatResponseDto() {}
66:     // Getters and Setters (Lines 67 to 111)
```
- **Lines 65-111**: No-arg constructor and full set of accessor methods.

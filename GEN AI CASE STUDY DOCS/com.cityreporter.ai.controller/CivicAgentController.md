# Class: `CivicAgentController`

- **Package**: `com.cityreporter.ai.controller`
- **Source File**: [`CivicAgentController.java`](file:///c:/Users/jayantv/OneDrive%20-%20Capgemini/Desktop/GEN%20AI%20Casestudy/cityreporter-ai-service/src/main/java/com/cityreporter/ai/controller/CivicAgentController.java)

---

## 1. Class Overview & Architectural Purpose
`CivicAgentController` is the primary Spring REST Controller for `cityreporter-ai-service`. It acts as the HTTP entry point for all client requests originating from web browsers or mobile devices.

It provides:
- Health and system metadata endpoint (`/health`).
- Unified chat gateway (`/api/v1/agent/chat`).
- Dedicated role copilot chat endpoints (`/resident/chat`, `/staff/chat`, `/admin/chat`).
- Quick-action upvoting of duplicate complaints (`/api/v1/agent/upvote`).
- Session state lifecycle management (`DELETE /api/v1/agent/session/{sessionId}`).

---

## 2. Class Declaration & Injected Dependencies

```java
16: @RestController
17: public class CivicAgentController {
18: 
19:     private final CivicOrchestratorService orchestratorService;
20:     private final CityReporterBackendClient backendClient;
21: 
22:     @Value("${gemini.model:gemini-2.5-flash}")
23:     private String modelName;
```

### Explanations:
- **Line 16**: `@RestController` combines `@Controller` and `@ResponseBody`. Every handler method serializes return values directly into JSON format in the HTTP response body.
- **Line 17**: Declares `CivicAgentController`.
- **Line 19**: Injects `CivicOrchestratorService` to route conversations through LangGraph or role copilots.
- **Line 20**: Injects `CityReporterBackendClient` to perform upvotes directly against the core database.
- **Line 22-23**: `@Value("${gemini.model:gemini-2.5-flash}")` injects the configured LLM model name for telemetry reporting.

---

## 3. Constructor

```java
25:     public CivicAgentController(CivicOrchestratorService orchestratorService, CityReporterBackendClient backendClient) {
26:         this.orchestratorService = orchestratorService;
27:         this.backendClient = backendClient;
28:     }
```
- Standard constructor-based dependency injection recommended by Spring.

---

## 4. Method-by-Method Detailed Code Walkthrough

### 4.1 `healthCheck()`
```java
30:     @GetMapping({"/", "/health"})
31:     public ResponseEntity<Map<String, Object>> healthCheck() {
32:         return ResponseEntity.ok(Map.of(
33:                 "status", "UP",
34:                 "service", "cityreporter-ai-service",
35:                 "framework", "LangGraph for Java (langgraph4j) + Spring AI",
36:                 "model", modelName,
37:                 "bbmp_bounds", Map.of(
38:                         "min_lat", BengaluruGeography.MIN_LAT,
39:                         "max_lat", BengaluruGeography.MAX_LAT,
40:                         "min_lon", BengaluruGeography.MIN_LON,
41:                         "max_lon", BengaluruGeography.MAX_LON
42:                 )
43:         ));
44:     }
```
- **Line 30**: `@GetMapping({"/", "/health"})` maps both root `/` and `/health` GET endpoints.
- **Lines 32-43**: Returns HTTP 200 OK containing service status (`UP`), frameworks in use (`LangGraph for Java + Spring AI`), the active LLM model, and the valid BBMP bounding coordinates for client reference.

---

### 4.2 `chatWithAssistant(@Valid @RequestBody ChatRequestDto request)`
```java
46:     @PostMapping("/api/v1/agent/chat")
47:     public ResponseEntity<ChatResponseDto> chatWithAssistant(@Valid @RequestBody ChatRequestDto request) {
48:         ChatResponseDto response = orchestratorService.processChatTurn(request);
49:         return ResponseEntity.ok(response);
50:     }
```
- **Line 46**: `@PostMapping("/api/v1/agent/chat")` handles standard conversational turns.
- **Line 47**: `@Valid` triggers Jakarta Bean Validation on `ChatRequestDto` (verifying `@NotBlank` message and sessionId). `@RequestBody` deserializes the JSON request.
- **Line 48**: Invokes `orchestratorService.processChatTurn(request)` which inspects the caller's persona/role and routes to either LangGraph or the staff/admin copilot.
- **Line 49**: Wraps the response in HTTP 200 OK.

---

### 4.3 `chatWithResidentCopilot(@Valid @RequestBody ChatRequestDto request)`
```java
52:     @PostMapping({"/api/v1/agent/resident/chat", "/api/v1/agent/citizen/chat"})
53:     public ResponseEntity<ChatResponseDto> chatWithResidentCopilot(@Valid @RequestBody ChatRequestDto request) {
54:         ChatResponseDto response = orchestratorService.processResidentTurn(request);
55:         return ResponseEntity.ok(response);
56:     }
```
- **Line 52**: Supports aliases `/resident/chat` and `/citizen/chat`.
- **Line 54**: Forces persona to `RESIDENT` and executes the turn through the LangGraph StateGraph pipeline.

---

### 4.4 `chatWithStaffCopilot(@Valid @RequestBody ChatRequestDto request)`
```java
58:     @PostMapping("/api/v1/agent/staff/chat")
59:     public ResponseEntity<ChatResponseDto> chatWithStaffCopilot(@Valid @RequestBody ChatRequestDto request) {
60:         ChatResponseDto response = orchestratorService.processStaffTurn(request);
61:         return ResponseEntity.ok(response);
62:     }
```
- Dedicated endpoint for field operations technicians.
- Executes `processStaffTurn`, allowing technicians to query assigned work, claim issues, and mark tickets `IN_PROGRESS` or `RESOLVED`.

---

### 4.5 `chatWithAdminCopilot(@Valid @RequestBody ChatRequestDto request)`
```java
64:     @PostMapping("/api/v1/agent/admin/chat")
65:     public ResponseEntity<ChatResponseDto> chatWithAdminCopilot(@Valid @RequestBody ChatRequestDto request) {
66:         ChatResponseDto response = orchestratorService.processAdminTurn(request);
67:         return ResponseEntity.ok(response);
68:     }
```
- Dedicated endpoint for city administrators.
- Executes `processAdminTurn` to retrieve live city KPIs, audit SLA breaches, inspect triage queues, and reassign tickets.

---

### 4.6 `upvoteIssue(@Valid @RequestBody UpvoteRequestDto request)`
```java
70:     @PostMapping("/api/v1/agent/upvote")
71:     public ResponseEntity<Map<String, Object>> upvoteIssue(@Valid @RequestBody UpvoteRequestDto request) {
72:         boolean success = backendClient.toggleUpvote(request.getIssueId(), request.getAuthToken());
73:         if (request.getSessionId() != null && !request.getSessionId().isBlank()) {
74:             orchestratorService.clearSession(request.getSessionId());
75:         }
76:         return ResponseEntity.ok(Map.of(
77:                 "success", success,
78:                 "issue_id", request.getIssueId(),
79:                 "message", success ? "Upvote registered successfully" : "Upvote failed"
80:         ));
81:     }
```
- **Line 72**: Directly instructs `backendClient` to upvote the specified issue in MySQL.
- **Lines 73-75**: If a `sessionId` is provided, clears the active conversational draft state in memory so the citizen can start a fresh session.
- **Lines 76-80**: Returns JSON with the upvote result and confirmation message.

---

### 4.7 `clearSessionState(@PathVariable String sessionId)`
```java
83:     @DeleteMapping("/api/v1/agent/session/{sessionId}")
84:     public ResponseEntity<Map<String, Object>> clearSessionState(@PathVariable String sessionId) {
85:         orchestratorService.clearSession(sessionId);
86:         return ResponseEntity.ok(Map.of(
87:                 "status", "CLEARED",
88:                 "sessionId", sessionId
89:         ));
90:     }
```
- **Line 83**: `@DeleteMapping("/api/v1/agent/session/{sessionId}")` handles explicit session deletion when a user closes a chat dialog or clicks "New Conversation".
- **Line 85**: Removes the state from the `sessionStore` map.
- **Lines 86-89**: Returns confirmation payload `{ "status": "CLEARED", "sessionId": "..." }`.

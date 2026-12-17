# Class: `CivicLangGraphOrchestrator`

- **Package**: `com.cityreporter.ai.graph`
- **Source File**: [`CivicLangGraphOrchestrator.java`](file:///c:/Users/jayantv/OneDrive%20-%20Capgemini/Desktop/GEN%20AI%20Casestudy/cityreporter-ai-service/src/main/java/com/cityreporter/ai/graph/CivicLangGraphOrchestrator.java)

---

## 1. Class Overview & System Role
`CivicLangGraphOrchestrator` is the central multi-agent workflow engine of the AI service. Built upon **LangGraph for Java** (`org.bsc.langgraph4j`), it orchestrates complex, multi-turn, stateful civic complaint resolution workflows by organizing specialized agent behaviors into discrete graph nodes connected by conditional and static edges.

It handles:
1. **Supervisor Routing & Intent Triage**: Evaluates user input against role permissions, active complaint drafts, and operational commands.
2. **Domain Specialist Diagnosis**: Conducts structured technical diagnostic interviews across Roads, Electrical, Sanitation, and Water domains.
3. **Geographic Validation & Lake Buffer Geofencing**: Ensures coordinates are strictly within BBMP boundaries and blocks illegal infrastructure complaints inside water bodies under NGT rules.
4. **Proximity Duplicate Interception**: Intercepts reports within 100 meters to prevent duplicate field dispatches.
5. **Interactive Review & Confirmation**: Generates complaint summary cards allowing citizens to modify priority, update location, or confirm.
6. **Municipal Dispatch**: Transmits validated ticket payloads to the backend API and generates official tracking identifiers (`ISS-2026-XXXXX`).
7. **Spring AI Policy RAG**: Retrieves verified municipal bylaws, SLAs, and fine structures using dense vector search.

---

## 2. Injected Dependencies & Session Store

```java
36: @Service
37: public class CivicLangGraphOrchestrator {
38: 
39:     private static final Logger log = LoggerFactory.getLogger(CivicLangGraphOrchestrator.class);
40: 
41:     private final CivicRagService ragService;
42:     private final GeminiApiClient geminiClient;
43:     private final CityReporterBackendClient backendClient;
44:     private final GeocodingService geocodingService;
45: 
46:     private CompiledGraph<CivicGraphState> compiledGraph;
47:     private final Map<String, CivicGraphState> sessionStore = new ConcurrentHashMap<>();
```
- Injects `CivicRagService`, `GeminiApiClient`, `CityReporterBackendClient`, and `GeocodingService`.
- `compiledGraph`: Stores the immutable, thread-safe compiled graph instance.
- `sessionStore`: Thread-safe `ConcurrentHashMap` mapping conversation `sessionId` to `CivicGraphState`.

---

## 3. LangGraph Construction (`@PostConstruct buildLangGraph()`)

```java
62:     @PostConstruct
63:     public void buildLangGraph() {
```
Called automatically after dependency injection to assemble the graph:

```java
66:         StateGraph<CivicGraphState> workflow = new StateGraph<>(CivicGraphState::new);
67: 
68:         // 1. Add LangGraph Nodes
69:         workflow.addNode("supervisor_router", node_async(this::supervisorRouterNode));
70:         workflow.addNode("roads_specialist", node_async(this::roadsSpecialistNode));
71:         workflow.addNode("electrical_specialist", node_async(this::electricalSpecialistNode));
72:         workflow.addNode("sanitation_specialist", node_async(this::sanitationSpecialistNode));
73:         workflow.addNode("water_specialist", node_async(this::waterSpecialistNode));
74:         workflow.addNode("geocoding_node", node_async(this::geocodingNode));
75:         workflow.addNode("duplicate_node", node_async(this::duplicateCheckNode));
76:         workflow.addNode("confirmation_node", node_async(this::confirmationNode));
77:         workflow.addNode("dispatch_node", node_async(this::dispatchNode));
78:         workflow.addNode("civic_rag_node", node_async(this::civicRagNode));
```
- Defines 10 nodes wrapped with `node_async(...)` for non-blocking asynchronous execution.

```java
80:         // 2. Graph Entry Point
81:         workflow.addEdge(START, "supervisor_router");
82: 
83:         // 3. Conditional Routing Map
84:         Map<String, String> routingMap = new HashMap<>();
85:         routingMap.put("ROADS", "roads_specialist");
86:         routingMap.put("ELECTRICAL", "electrical_specialist");
87:         routingMap.put("SANITATION", "sanitation_specialist");
88:         routingMap.put("WATER", "water_specialist");
89:         routingMap.put("GEOCODE", "geocoding_node");
90:         routingMap.put("DUPLICATE", "duplicate_node");
91:         routingMap.put("CONFIRM", "confirmation_node");
92:         routingMap.put("DISPATCH", "dispatch_node");
93:         routingMap.put("RAG", "civic_rag_node");
94:         routingMap.put("END", END);
95: 
96:         workflow.addConditionalEdges("supervisor_router", edge_async(state -> state.getNextNode()), routingMap);
```
- Sets `START -> supervisor_router`.
- Conditional edges evaluate `state.getNextNode()` against `routingMap`.

```java
98:         // 4. Specialist & Sequential Transitions
99:         workflow.addEdge("roads_specialist", END);
100:         workflow.addEdge("electrical_specialist", END);
101:         workflow.addEdge("sanitation_specialist", END);
102:         workflow.addEdge("water_specialist", END);
103:         workflow.addEdge("geocoding_node", "duplicate_node");
104:         workflow.addEdge("duplicate_node", "confirmation_node");
105:         workflow.addEdge("confirmation_node", END);
106:         workflow.addEdge("dispatch_node", END);
107:         workflow.addEdge("civic_rag_node", END);
108: 
109:         // 5. Compilation
110:         this.compiledGraph = workflow.compile();
```
- Sequential linear chain: `geocoding_node -> duplicate_node -> confirmation_node -> END`.
- Specialist nodes output questions directly to the citizen and terminate at `END`.
- `compile()` validates graph connectivity and produces the executable `compiledGraph`.

---

## 4. Execution Lifecycle (`processTurn(ChatRequestDto request)`)

```java
120:     public ChatResponseDto processTurn(ChatRequestDto request) {
```
1. **Session Hydration (Lines 122-134)**:
   - Retrieves or creates `CivicGraphState` from `sessionStore`.
   - Populates user message, user role, user name, and authentication tokens.
2. **Coordinate & Attachment Binding (Lines 136-146)**:
   - Ingests latitude/longitude and photo attachments sent directly by frontend controls.
3. **Graph Invocation (Lines 148-157)**:
   - Invokes `compiledGraph.invoke(state.toMap())`.
   - Updates `sessionStore` with the output state.
4. **Dialogue Turn Persistence (Lines 159-176)**:
   - Asynchronously sends turn metadata (`userMessage`, `assistantMessage`, `activeAgent`, `toolsCalled`) to MySQL via `backendClient.saveChatTurn`.
5. **Response Translation (Line 178)**:
   - Transforms `CivicGraphState` into `ChatResponseDto` including execution latency and evaluated node count.

---

## 5. Node-by-Node Detailed Walkthrough

### 5.1 `supervisorRouterNode(CivicGraphState state)` (Lines 191-440)
The router implements a 10-step decision tree:
- **Branch 0 (Lines 195-204)**: If `state.isComplete()`, resets draft state so the user can start a new complaint.
- **Branch 1 (Lines 206-212)**: Handles `/capability` and `help` commands.
- **Branch 2 (Lines 214-221)**: Handles identity inquiries (`"who am i"`).
- **Branch 3 (Lines 223-238) [Citizen Access Guard]**: Blocks residents from requesting staff/admin operations (closing issues or viewing internal triage backlogs).
- **Branch 4 (Lines 240-253)**: Handles `"cancel draft"` / `"discard"`, resetting active draft state.
- **Branch 5 (Lines 255-290)**: Handles `"edit details"` / `"edit"`, outputting the exact current draft fields and showing options to adjust priority or location.
- **Branch 6 (Lines 292-325) [Confirmation Updates]**:
  - If user replies `"confirm"` / `"submit"`, routes to `DISPATCH`.
  - If user adjusts priority (`"change priority to high"`), updates priority and redisplays the summary.
  - If user provides a new area or coordinates, routes to `GEOCODE`.
- **Branch 7 (Lines 330-350) [Active Complaint Policy Guard]**: If a draft is in progress, blocks policy inquiries until the draft is submitted or cancelled.
- **Branch 8 (Lines 352-382) [Active Complaint Collision Guard]**: If a draft is in progress, blocks reporting a second issue until the active draft is resolved.
- **Branch 9 (Lines 384-403)**: If user provides standalone GPS coordinates with no active draft, records coordinates and asks which issue type occurred.
- **Branch 10 (Lines 405-439)**:
  - If query is an SLA or bylaw question $\rightarrow$ routes to `RAG`.
  - If diagnostics are satisfied but location is pending $\rightarrow$ prompts for location.
  - If domain keyword matched $\rightarrow$ routes to domain specialist (`ROADS`, `ELECTRICAL`, `SANITATION`, `WATER`).

---

### 5.2 Specialist Nodes (Lines 442-638)
1. **`roadsSpecialistNode`**:
   - Assigns category `1` (`ROADS_POTHOLE`).
   - Extracts depth (`"crater"`, `"4 inch"`, `"shallow"`, etc.) and position (junction vs lane).
   - Flags skidding hazard for two-wheelers.
   - Sets `diagnosticsSatisfied = true`.
2. **`electricalSpecialistNode`**:
   - Assigns category `2` (`ELECTRICAL_STREETLIGHT`).
   - Diagnoses active sparking / dangling wires (`CRITICAL`), full corridor blackouts (`HIGH`), or single lamp outages (`MEDIUM`).
   - Extracts stenciled pole tags using regex `\b(?:pole|tag)\s*#?\s*([a-zA-Z0-9-]+)\b`.
3. **`sanitationSpecialistNode`**:
   - Assigns category `3` (`SANITATION_GARBAGE`).
   - Diagnoses C&D debris, dead animal carcass emergencies (`CRITICAL`), or chronic garbage blackspots.
4. **`waterSpecialistNode`**:
   - Assigns category `4` (`WATER_LEAKAGE`).
   - Diagnoses open/broken manhole drowning hazards (`CRITICAL`), potable trunk pipe bursts (`HIGH`), or sewage overflows.

---

### 5.3 `geocodingNode(CivicGraphState state)` (Lines 640-672)
- Enforces `BengaluruGeography.isWithinBengaluru(lat, lon)`. Rejects out-of-boundary locations.
- Enforces Lake Protection: Rejects physical road or streetlight reports inside protected lake bodies under NGT rules.
- Reverse geocodes the coordinates into an address string if empty.

---

### 5.4 `duplicateCheckNode(CivicGraphState state)` (Lines 674-699)
- Calls `backendClient.checkNearbyDuplicates` with 100-meter radius.
- If a duplicate ticket exists, populates `nearbyCandidates` and alerts the citizen with an "Upvote Existing Ticket" card.
- If no duplicate exists, passes through to `confirmation_node`.

---

### 5.5 `confirmationNode(CivicGraphState state)` (Lines 701-732)
- Formats `IssueDraftDto` into a structured markdown confirmation review card:
  - Category, Department, Priority, Location Address, Coordinates, and Diagnostics.
- Sets `requires_confirmation = true`.

---

### 5.6 `dispatchNode(CivicGraphState state)` (Lines 734-772)
- Assembles final payload and sends to `backendClient.createIssue`.
- Captures generated tracking number (`ISS-2026-XXXXX`).
- Sets `is_complete = true`, resets draft fields, and outputs dispatch confirmation with department details.

---

### 5.7 `civicRagNode(CivicGraphState state)` (Lines 774-821)
- Calls `ragService.retrieveCivicKnowledge(query, 5)` to fetch the top 5 relevant policy chunks.
- Assembles system prompt with official citation context and strict markdown hierarchy guidelines.
- Prompts Gemini (`gemini-2.5-flash`) and populates `state.setReply()` and `state.setCitations()`.

---

### 5.8 Utility Methods (Lines 827-913)
- **`classifyDomain`**: Regex classifier returning `"SANITATION"`, `"ELECTRICAL"`, `"WATER"`, `"ROADS"`, or `null`.
- **`extractLocationFromText`**: Extracts regex coordinates (`lat, lon`) or matches 8 key Bengaluru landmarks (Koramangala, Indiranagar, Whitefield, etc.).
- **`toResponseDto`**: Maps `CivicGraphState` properties to `ChatResponseDto`.
- **`getCapabilitiesGuide`**: Formats the multi-agent capability menu.

# Class: `CityReporterBackendClient`

- **Package**: `com.cityreporter.ai.client`
- **Source File**: [`CityReporterBackendClient.java`](file:///c:/Users/jayantv/OneDrive%20-%20Capgemini/Desktop/GEN%20AI%20Casestudy/cityreporter-ai-service/src/main/java/com/cityreporter/ai/client/CityReporterBackendClient.java)

---

## 1. Class Overview & Architectural Purpose
`CityReporterBackendClient` is a Spring `@Component` that acts as the dedicated HTTP integration adapter between the AI Service (`cityreporter-ai-service` on port `8085`) and the core application backend (`CityReporter` running on port `8082`).

It utilizes Spring 6's modern fluent **`RestClient`** API to execute synchronous HTTP requests. It handles:
- **Proximity duplicate detection** (`GET /api/v1/issues/nearby` with fallback to `POST`).
- **Official complaint submission** (`POST /api/v1/issues`).
- **Ticket upvoting** (`POST /api/v1/issues/{id}/upvote`).
- **Executive queries** (`/api/v1/admin/analytics/dashboard`, `/api/v1/admin/issues/unresolved`, `/api/v1/admin/users`, `/api/v1/issues/{id}/assign`).
- **Field staff operations** (`/api/v1/staff/assigned`, `/api/v1/staff/claim/{id}`, `/api/v1/issues/{id}/status`).
- **Chat turn history persistence** (`POST /api/v1/chat/turn`).
- **Agent telemetry metrics** (`POST /api/v1/telemetry/agent`).

---

## 2. Class Declaration & Member Variables

```java
16: @Component
17: public class CityReporterBackendClient {
18: 
19:     private static final Logger log = LoggerFactory.getLogger(CityReporterBackendClient.class);
20:     private final RestClient restClient;
21: 
22:     @Value("${cityreporter.backend.url:http://localhost:8082}")
23:     private String backendUrl = "http://localhost:8082";
```

### Explanations:
- **Line 16**: `@Component` registers this class as a Spring singleton bean available for dependency injection across orchestrators and services.
- **Line 19**: `log` creates an SLF4J logger instance for debugging network activity and logging warnings.
- **Line 20**: `restClient` holds an instance of Spring's `RestClient` configured with a 20-second timeout.
- **Line 22-23**: `@Value("${cityreporter.backend.url:http://localhost:8082}")` reads the target backend endpoint from `application.yml` or the environment, defaulting to `http://localhost:8082`.

---

## 3. Constructors

```java
25:     @Autowired
26:     public CityReporterBackendClient(@Qualifier("backendRestClient") RestClient restClient) {
27:         this.restClient = restClient;
28:     }
29: 
30:     public CityReporterBackendClient(RestClient restClient, String backendUrl) {
31:         this.restClient = restClient;
32:         if (backendUrl != null && !backendUrl.isBlank()) {
33:             this.backendUrl = backendUrl;
34:         }
35:     }
```

### Explanations:
- **Lines 25-28 (Primary Spring Constructor)**: Injects the specific `@Qualifier("backendRestClient")` bean declared in `AppConfig`. This ensures the preconfigured base URL and timeouts are applied.
- **Lines 30-35 (Test / Programmatic Constructor)**: Overloaded constructor allowing unit tests or integration harnesses to pass a mock `RestClient` and a custom `backendUrl`.

---

## 4. Method-by-Method Detailed Code Walkthrough

### 4.1 `resolveUri(String relativePath)`
```java
37:     private String resolveUri(String relativePath) {
38:         if (relativePath.startsWith("http://") || relativePath.startsWith("https://")) {
39:             return relativePath;
40:         }
41:         String base = (backendUrl != null && !backendUrl.isBlank()) ? backendUrl.replaceAll("/+$", "") : "http://localhost:8082";
42:         String rel = relativePath.startsWith("/") ? relativePath : "/" + relativePath;
43:         return base + rel;
44:     }
```
- **Line 38-40**: If `relativePath` is already an absolute URL (starts with `http://` or `https://`), it returns it unmodified.
- **Line 41**: Strips trailing slashes from `backendUrl` using regex `replaceAll("/+$", "")` to avoid double slashes. Defaults to `http://localhost:8082` if blank.
- **Line 42**: Ensures `relativePath` begins with a forward slash.
- **Line 43**: Concatenates base and relative path to produce a normalized absolute URL.

---

### 4.2 `checkNearbyDuplicates(Double lat, Double lon, Integer categoryId, Double radiusMeters, String token)`
```java
47:     public List<Map<String, Object>> checkNearbyDuplicates(Double lat, Double lon, Integer categoryId, Double radiusMeters, String token) {
```
**Purpose**: Calls the core backend to find existing open complaints within a given radius (e.g. 100 meters) of the reported GPS location in the same category.
- **Line 49-50**: Defaults `radius` to `100.0` meters and `catId` to `1` (Roads) if null.
- **Line 51-52**: Builds the URL with query parameters formatted using `Locale.US` to ensure decimal dots (e.g. `12.9715`, not `12,9715`).
- **Line 54-57**: Initiates a `restClient.get()` request and attaches the Authorization Bearer header if a user token is provided.
- **Line 59-62**: Retrieves the body into a `ParameterizedTypeReference<Map<String, Object>>` and returns the `data` list if present.
- **Line 63-65**: If the GET request fails (e.g. HTTP 405 or unsupported query params), logs a warning and executes the **POST fallback**:
  - **Lines 66-71**: Constructs a JSON body with keys `latitude`, `longitude`, `categoryId`, `radiusMeters`.
  - **Lines 73-85**: Sends a `POST` request to `/api/v1/issues/nearby` with the JSON payload.
- **Line 90**: Returns `Collections.emptyList()` if both GET and POST requests fail or yield no matches.

---

### 4.3 `createIssue(Map<String, Object> payload, String token)`
```java
94:     public Map<String, Object> createIssue(Map<String, Object> payload, String token) {
```
**Purpose**: Dispatches a confirmed complaint payload to `POST /api/v1/issues` in the core backend.
- **Lines 96-99**: Prepares a `POST` request to `/api/v1/issues`, sets Content-Type to `application/json`, and attaches the request payload.
- **Lines 101-103**: Attaches the citizen's JWT Bearer token so the ticket is credited to their account.
- **Lines 105-108**: Deserializes the response. If the response wraps an inner `"data"` object, returns that; otherwise returns the full response map.
- **Lines 110-113**: If an exception occurs, logs a warning and throws a `RuntimeException` with descriptive context so the calling graph node can handle it.

---

### 4.4 `toggleUpvote(Integer issueId, String token)`
```java
116:     public boolean toggleUpvote(Integer issueId, String token) {
```
**Purpose**: Upvotes an existing nearby duplicate ticket instead of creating a redundant one.
- **Lines 118-123**: Sends `POST /api/v1/issues/{issueId}/upvote` with the user's Bearer token.
- **Line 125-126**: Calls `.toBodilessEntity()` and returns `true` on HTTP 200 OK.
- **Lines 127-130**: Catches network/API exceptions, logs a warning, and returns `false`.

---

### 4.5 `getUnresolvedIssues(String token)`
```java
134:     public List<Map<String, Object>> getUnresolvedIssues(String token) {
```
**Purpose**: Retrieves open, unresolved civic issues for administrative monitoring and SLA auditing.
- **Lines 136-151**: Queries primary endpoint `GET /api/v1/admin/issues/unresolved`. Parses either the `"data"` array or the Spring Data Page `"content"` array.
- **Lines 152-174**: If the primary endpoint fails, triggers a fallback to `GET /api/v1/issues/unresolved` to ensure compatibility across backend controller variants.
- **Line 175**: Returns `Collections.emptyList()` if both fail.

---

### 4.6 `getIssuesByStatus(String status, String token)` & `getAllIssues(String token)`
```java
179:     public List<Map<String, Object>> getIssuesByStatus(String status, String token)
204:     public List<Map<String, Object>> getAllIssues(String token)
```
- Filters issues by status (e.g. `CLOSED`, `RESOLVED`, `IN_PROGRESS`) using query parameters `status={status}&size=50`.
- Supports both Spring Data Page structure (`content`) and generic envelope structure (`data`).

---

### 4.7 `getMyReports(String token)`
```java
229:     public List<Map<String, Object>> getMyReports(String token)
```
- Fetches the caller's personal reported complaints via `GET /api/v1/issues/my-reports`, with automatic fallback to `/api/v1/issues/my`.

---

### 4.8 `getStaffAssignedIssues(String scope, String token)`
```java
274:     public List<Map<String, Object>> getStaffAssignedIssues(String scope, String token)
```
**Purpose**: Queries field work orders for the Staff Copilot.
- **Line 276**: Defaults `scope` to `"all"` (options include `"me"` for personal tasks or `"dept"` for department queues).
- **Lines 277-282**: Calls `GET /api/v1/staff/assigned?scope={scope}&size=50` with the technician's JWT token.

---

### 4.9 `claimIssue(Long issueId, String token)`
```java
300:     public Map<String, Object> claimIssue(Long issueId, String token)
```
**Purpose**: Allows field staff to self-assign an unassigned ticket.
- **Lines 302-308**: Sends `POST /api/v1/staff/claim/{issueId}`.
- **Lines 309-317**: Returns the updated ticket object or throws a `RuntimeException`.

---

### 4.10 `updateIssueStatus(Long issueId, String targetStatus, String reasonNote, String token)`
```java
321:     public Map<String, Object> updateIssueStatus(Long issueId, String targetStatus, String reasonNote, String token)
```
**Purpose**: Changes the lifecycle status of an issue (e.g. `IN_PROGRESS`, `ON_HOLD`, `RESOLVED`).
- **Lines 323-326**: Populates payload with `targetStatus` and `reasonNote` (defaults note to `"Updated via Staff AI Copilot"`).
- **Lines 327-334**: Executes `PATCH /api/v1/issues/{issueId}/status`.

---

### 4.11 `getDashboardAnalytics(String token)` & `getAdminUsers(String token)`
```java
348:     public Map<String, Object> getDashboardAnalytics(String token)
369:     public List<Map<String, Object>> getAdminUsers(String token)
```
- `getDashboardAnalytics`: Fetches executive metrics (total issues, active, resolved, overdue, SLA compliance rate).
- `getAdminUsers`: Queries the system user directory for staff assignment routing.

---

### 4.12 `assignIssue(Long issueId, Long departmentId, Long staffId, String notes, String token)`
```java
389:     public Map<String, Object> assignIssue(Long issueId, Long departmentId, Long staffId, String notes, String token)
```
- Dispatches or reassigns a ticket to a department and specific field engineer via `POST /api/v1/issues/{issueId}/assign`.

---

### 4.13 `saveChatTurn(Map<String, Object> turnPayload)` & `sendTelemetry(...)`
```java
416:     public void saveChatTurn(Map<String, Object> turnPayload)
430:     public void sendTelemetry(Map<String, Object> telemetryPayload)
```
- **`saveChatTurn`**: Non-blocking asynchronous persistence of every conversation message turn to MySQL via `POST /api/v1/chat/turn`. Silently skips if the backend is temporarily offline.
- **`sendTelemetry`**: Posts execution token metrics and latency data to `/api/v1/telemetry/agent`.

---

### 4.14 `formatBearer(String token)`
```java
443:     private String formatBearer(String token) {
444:         if (token.startsWith("Bearer ") || token.startsWith("bearer ")) {
445:             return token;
446:         }
447:         return "Bearer " + token;
448:     }
```
- Normalizes token strings to guarantee valid HTTP `Authorization: Bearer <token>` header syntax.

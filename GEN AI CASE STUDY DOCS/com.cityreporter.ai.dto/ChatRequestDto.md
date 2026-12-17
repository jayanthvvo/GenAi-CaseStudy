# Class: `ChatRequestDto`

- **Package**: `com.cityreporter.ai.dto`
- **Source File**: [`ChatRequestDto.java`](file:///c:/Users/jayantv/OneDrive%20-%20Capgemini/Desktop/GEN%20AI%20Casestudy/cityreporter-ai-service/src/main/java/com/cityreporter/ai/dto/ChatRequestDto.java)

---

## 1. Class Overview & Purpose
`ChatRequestDto` represents the incoming JSON request payload sent by client applications to `/api/v1/agent/chat` and related copilot endpoints. It supports both modern frontend conventions (`snake_case`) and standard Java bean properties (`camelCase`) through `@JsonProperty` and `@JsonAlias`.

---

## 2. Line-by-Line Code Breakdown

```java
1: package com.cityreporter.ai.dto;
2: 
3: import com.fasterxml.jackson.annotation.JsonAlias;
4: import com.fasterxml.jackson.annotation.JsonProperty;
5: import jakarta.validation.constraints.NotBlank;
6: 
7: import java.util.*;
```
- **Lines 1-7**: Imports Jackson annotation support (`@JsonAlias`, `@JsonProperty`) and Jakarta validation constraint `@NotBlank`.

```java
9: public class ChatRequestDto {
10: 
11:     @NotBlank(message = "Message must not be empty")
12:     private String message;
```
- **Line 11-12**: `message`: The user's input text (e.g. "I want to report a pothole on 100ft road Indiranagar"). Marked with `@NotBlank` to prevent blank requests.

```java
14:     @NotBlank(message = "Session ID is required")
15:     @JsonProperty("session_id")
16:     @JsonAlias("sessionId")
17:     private String sessionId;
```
- **Lines 14-17**: `sessionId`: Unique conversation UUID. Enforces conversational state continuity across multi-turn exchanges. Required (`@NotBlank`). Accepts either `"session_id"` or `"sessionId"`.

```java
19:     @JsonProperty("auth_token")
20:     @JsonAlias("authToken")
21:     private String authToken;
```
- **Lines 19-21**: `authToken`: JWT token from the client. Passed through to the backend to authenticate issue creation and upvotes.

```java
23:     private Double latitude;
24:     private Double longitude;
```
- **Lines 23-24**: Explicit GPS coordinates if supplied by the browser's Geolocation API.

```java
26:     @JsonProperty("address_text")
27:     @JsonAlias("addressText")
28:     private String addressText;
```
- **Lines 26-28**: Human-readable location or landmark (e.g., "Indiranagar 100ft Road, Bengaluru").

```java
30:     @JsonProperty("attachment_keys")
31:     @JsonAlias("attachmentKeys")
32:     private List<String> attachmentKeys = new ArrayList<>();
```
- **Lines 30-32**: S3 / storage object keys representing photo evidence uploaded by the user.

```java
34:     @JsonProperty("user_name")
35:     @JsonAlias("userName")
36:     private String userName;
37: 
38:     @JsonProperty("user_email")
39:     @JsonAlias("userEmail")
40:     private String userEmail;
41: 
42:     @JsonProperty("user_role")
43:     @JsonAlias("userRole")
44:     private String userRole;
```
- **Lines 34-44**: Caller profile information (`userName`, `userEmail`, `userRole`). Used by guardrails and copilots to personalize replies and enforce permissions.

```java
46:     @JsonProperty("persona")
47:     @JsonAlias({"agent_persona", "agentPersona", "agentType"})
48:     private String persona;
```
- **Lines 46-48**: Desired agent persona (`"RESIDENT"`, `"STAFF"`, `"ADMIN"`). Accepts multiple aliases for frontend backwards compatibility.

```java
50:     @JsonProperty("recent_messages")
51:     @JsonAlias("recentMessages")
52:     private List<Map<String, Object>> recentMessages = new ArrayList<>();
```
- **Lines 50-52**: Optional list of recent turns for client-side chat hydration.

```java
54:     public ChatRequestDto() {}
55: 
56:     // Getters and Setters (Lines 56 to 91)
```
- **Lines 54-91**: Default no-arg constructor required for Jackson reflection, followed by standard public getters and setters for all encapsulated fields.

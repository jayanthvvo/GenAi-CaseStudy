# Class: `UpvoteRequestDto`

- **Package**: `com.cityreporter.ai.dto`
- **Source File**: [`UpvoteRequestDto.java`](file:///c:/Users/jayantv/OneDrive%20-%20Capgemini/Desktop/GEN%20AI%20Casestudy/cityreporter-ai-service/src/main/java/com/cityreporter/ai/dto/UpvoteRequestDto.java)

---

## 1. Class Overview & Purpose
`UpvoteRequestDto` encapsulates the parameters required by the `/api/v1/agent/upvote` endpoint when a citizen chooses to upvote an existing ticket (intercepted within 100 meters) rather than creating a duplicate complaint.

---

## 2. Line-by-Line Code Breakdown

```java
1: package com.cityreporter.ai.dto;
2: 
3: import com.fasterxml.jackson.annotation.JsonAlias;
4: import com.fasterxml.jackson.annotation.JsonProperty;
5: import jakarta.validation.constraints.NotNull;
6: 
7: public class UpvoteRequestDto {
8: 
9:     @JsonProperty("session_id")
10:     @JsonAlias("sessionId")
11:     private String sessionId;
```
- **Lines 1-11**: Declares package, imports, and `sessionId`. Passing `sessionId` allows the controller to clear the citizen's in-progress draft once the upvote succeeds.

```java
13:     @NotNull
14:     @JsonProperty("issue_id")
15:     @JsonAlias("issueId")
16:     private Integer issueId;
```
- **Lines 13-16**: `issueId`: The database primary key of the ticket being upvoted. Annotated with `@NotNull` to reject empty requests.

```java
18:     @JsonProperty("auth_token")
19:     @JsonAlias("authToken")
20:     private String authToken;
```
- **Lines 18-20**: `authToken`: The citizen's JWT authorization token passed to the core backend to register the upvote.

```java
22:     public UpvoteRequestDto() {}
23: 
24:     public String getSessionId() { return sessionId; }
25:     public void setSessionId(String sessionId) { this.sessionId = sessionId; }
26: 
27:     public Integer getIssueId() { return issueId; }
28:     public void setIssueId(Integer issueId) { this.issueId = issueId; }
29: 
30:     public String getAuthToken() { return authToken; }
31:     public void setAuthToken(String authToken) { this.authToken = authToken; }
32: }
```
- **Lines 22-32**: Default constructor and accessor methods.

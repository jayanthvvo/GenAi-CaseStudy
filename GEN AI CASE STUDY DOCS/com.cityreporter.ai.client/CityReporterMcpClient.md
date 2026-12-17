# Class: `CityReporterMcpClient`

- **Package**: `com.cityreporter.ai.client`
- **Source File**: [`CityReporterMcpClient.java`](file:///c:/Users/jayantv/OneDrive%20-%20Capgemini/Desktop/GEN%20AI%20Casestudy/cityreporter-ai-service/src/main/java/com/cityreporter/ai/client/CityReporterMcpClient.java)

---

## Overview

`CityReporterMcpClient` communicates over **JSON-RPC 2.0** (`POST /mcp`) with `CityReporter-MCP-Server` (`http://localhost:8085/mcp` when `cityreporter.mcp.enabled=true`).

## Key Capabilities
* Tool discovery (`tools/list`), resource discovery (`resources/list`), SOP resource retrieval (`resources/read`), and tool execution (`tools/call`).
* Null-safe `tokenArgs(token)` parameter construction preventing `NullPointerException` when `authToken` is absent.
* Exposes full details for upvote toggling (`upvoteCivicIssueDetails` returning `hasUserUpvoted` + `upvoteCount`) and explicit proof parameters for `updateTicketStatus` (`resolutionNotes`, `beforeImageKey`, `afterImageKey`).

# Class: `AdminAgentService`

- **Package**: `com.cityreporter.ai.service`
- **Source File**: [`AdminAgentService.java`](file:///c:/Users/jayantv/OneDrive%20-%20Capgemini/Desktop/GEN%20AI%20Casestudy/cityreporter-ai-service/src/main/java/com/cityreporter/ai/service/AdminAgentService.java)

---

## Overview & Refactored ReAct Architecture

`AdminAgentService` implements the **Executive Operations Copilot** (`ADMIN_LANGGRAPH_REACT`) powered by `LangGraphReactEngine`, `OpenAiApiClient`, `AgentSessionRegistry`, `CityReporterMcpClient` (`ExecutiveAdminTools`), `CityReporterBackendClient`, and `CivicRagService`.

There is **zero keyword/regex command parsing**. The LLM autonomously chains goal lifecycle tools (`set_active_goal`, `mark_goal_achieved`, `cancel_active_goal`) with administrative tools:
* `get_city_analytics`
* `get_overdue_sla_breaches` (checks `isOverdue == true`)
* `get_unassigned_triage` (checks `assignedStaffId == null && assignedStaffName == null`)
* `get_open_issues`
* `get_issues_by_status` (accepts `REPORTED`, `UNDER_REVIEW`, `ASSIGNED`, `IN_PROGRESS`, `ON_HOLD`, `RESOLVED`, `CLOSED`, `REJECTED`)
* `get_staff_directory` (filters `ROLE_STAFF`) & `get_departments`
* `reassign_ticket` (requires `issue_id` and `department_id`, with optional `staff_id` & `notes`)
* `search_civic_knowledge`

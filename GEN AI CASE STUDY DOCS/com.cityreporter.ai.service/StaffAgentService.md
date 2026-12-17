# Class: `StaffAgentService`

- **Package**: `com.cityreporter.ai.service`
- **Source File**: [`StaffAgentService.java`](file:///c:/Users/jayantv/OneDrive%20-%20Capgemini/Desktop/GEN%20AI%20Casestudy/cityreporter-ai-service/src/main/java/com/cityreporter/ai/service/StaffAgentService.java)

---

## Overview & Refactored ReAct Architecture

`StaffAgentService` implements the **Field Operations Copilot** (`STAFF_LANGGRAPH_REACT`) powered by `LangGraphReactEngine`, `OpenAiApiClient`, `AgentSessionRegistry`, `CityReporterMcpClient` (`FieldStaffTools`), `CityReporterBackendClient`, and `CivicRagService`.

There is **zero keyword/regex command parsing**. The LLM autonomously calls goal lifecycle tools (`set_active_goal`, `mark_goal_achieved`, `cancel_active_goal`) and field tools:
* `get_my_tasks` (`scope="me"`, non-terminal issues)
* `get_department_queue` (`scope="dept"`, unassigned non-terminal issues)
* `get_overdue_tasks` (`scope="me"`, `isOverdue=true` non-terminal issues)
* `claim_ticket` (strictly same-department pool)
* `update_ticket_status` (`IN_PROGRESS`, `ON_HOLD` with `reason_note`, `RESOLVED` requiring `resolution_notes` + `before_image_key` + `after_image_key`)
* `read_repair_sop` & `search_civic_knowledge`

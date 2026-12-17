package com.cityreporter.ai;

import com.cityreporter.ai.agent.AgentTool;
import com.cityreporter.ai.client.CityReporterBackendClient;
import com.cityreporter.ai.client.OpenAiApiClient;
import com.cityreporter.ai.client.OpenAiApiClient.FunctionCallPart;
import com.cityreporter.ai.client.OpenAiApiClient.ToolTurnResult;
import com.cityreporter.ai.dto.ChatRequestDto;
import com.cityreporter.ai.dto.ChatResponseDto;
import com.cityreporter.ai.graph.CivicLangGraphOrchestrator;
import com.cityreporter.ai.rag.CivicRagService;
import com.cityreporter.ai.rag.SpringAiOpenAiEmbeddingModel;
import com.cityreporter.ai.service.AdminAgentService;
import com.cityreporter.ai.service.CivicOrchestratorService;
import com.cityreporter.ai.service.GeocodingService;
import com.cityreporter.ai.service.StaffAgentService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CivicAgentEndToEndTest {

    private ObjectMapper mapper;
    private OpenAiApiClient mockOpenAiClient;
    private CityReporterBackendClient mockBackendClient;
    private CivicRagService ragService;
    private CivicOrchestratorService orchestratorService;

    @BeforeEach
    void setUp() {
        mapper = new ObjectMapper();
        OpenAiApiClient realEmbeddingClient = new OpenAiApiClient(RestClient.builder().build(), mapper);
        mockOpenAiClient = mock(OpenAiApiClient.class);
        when(mockOpenAiClient.getModel()).thenReturn("gpt-4o-mini");

        SpringAiOpenAiEmbeddingModel embeddingModel = new SpringAiOpenAiEmbeddingModel(realEmbeddingClient);
        ragService = new CivicRagService(embeddingModel);
        ragService.init();

        GeocodingService geocodingService = new GeocodingService(RestClient.builder().build(), mapper);
        mockBackendClient = mock(CityReporterBackendClient.class);
        when(mockBackendClient.getCategories()).thenReturn(List.of(
                Map.of("id", 1, "code", "ROADS_POTHOLE", "name", "Potholes & Road Damage", "departmentCode", "ROADS"),
                Map.of("id", 4, "code", "WATER_DRAIN", "name", "Water Supply & Drainage", "departmentCode", "WATER")));
        when(mockBackendClient.getDepartments()).thenReturn(List.of(
                Map.of("id", 1, "code", "ROADS", "name", "Roads & Infrastructure")));
        when(mockBackendClient.checkNearbyDuplicates(any(), any(), any(), any(), any())).thenReturn(List.of());

        CivicLangGraphOrchestrator citizenOrchestrator = new CivicLangGraphOrchestrator(
                ragService, mockOpenAiClient, mockBackendClient, geocodingService);
        StaffAgentService staffService = new StaffAgentService(mockBackendClient, mockOpenAiClient);
        AdminAgentService adminService = new AdminAgentService(mockBackendClient, mockOpenAiClient);

        orchestratorService = new CivicOrchestratorService(citizenOrchestrator, staffService, adminService);
    }

    private ToolTurnResult toolCallResult(List<FunctionCallPart> calls) {
        List<Map<String, Object>> toolCalls = new ArrayList<>();
        for (FunctionCallPart call : calls) {
            String argsJson;
            try {
                argsJson = mapper.writeValueAsString(call.args());
            } catch (Exception e) {
                argsJson = "{}";
            }
            toolCalls.add(Map.of(
                    "id", call.id(),
                    "type", "function",
                    "function", Map.of("name", call.name(), "arguments", argsJson)));
        }
        return new ToolTurnResult(
                true,
                Map.of("role", "assistant", "tool_calls", toolCalls),
                calls,
                "",
                null,
                100,
                30,
                130);
    }

    private ToolTurnResult textResult(String text) {
        return new ToolTurnResult(
                true,
                Map.of("role", "assistant", "content", text),
                List.of(),
                text,
                null,
                120,
                40,
                160);
    }

    private void recordTrailingToolMessages(List<Map<String, Object>> history, List<Object> collector) {
        if (history == null || history.isEmpty()) return;
        Map<String, Object> last = history.get(history.size() - 1);
        if (!"tool".equals(last.get("role"))) return;
        List<Map<String, Object>> batch = new ArrayList<>();
        for (int i = history.size() - 1; i >= 0; i--) {
            Map<String, Object> msg = history.get(i);
            if ("tool".equals(msg.get("role"))) {
                batch.add(0, msg);
            } else {
                break;
            }
        }
        collector.add(batch);
    }

    private ChatRequestDto req(String sessionId, String persona, String role, String message) {
        ChatRequestDto dto = new ChatRequestDto();
        dto.setSessionId(sessionId);
        dto.setPersona(persona);
        dto.setUserRole(role);
        dto.setAuthToken("test-jwt-token");
        dto.setUserName("Test User");
        dto.setMessage(message);
        return dto;
    }

    @Test
    void testOpenAiCorporateGatewayWireFormatForChatAndEmbeddings() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        OpenAiApiClient client = new OpenAiApiClient(builder.build(), mapper);
        ReflectionTestUtils.setField(client, "apiKey", "corp-openai-secret-123");
        ReflectionTestUtils.setField(client, "baseUrl", "https://openai.generative.engine.capgemini.com/v1");
        ReflectionTestUtils.setField(client, "model", "gpt-4o-mini");
        ReflectionTestUtils.setField(client, "embeddingModel", "text-embedding-3-small");

        server.expect(requestTo("https://openai.generative.engine.capgemini.com/v1/chat/completions"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer corp-openai-secret-123"))
                .andExpect(content().string(containsString("\"model\":\"gpt-4o-mini\"")))
                .andExpect(content().string(containsString("\"type\":\"object\"")))
                .andRespond(withSuccess("""
                        {
                          "choices": [{
                            "finish_reason": "tool_calls",
                            "message": {
                              "role": "assistant",
                              "content": null,
                              "tool_calls": [{
                                "id": "call_xyz",
                                "type": "function",
                                "function": {
                                  "name": "set_active_goal",
                                  "arguments": "{\\"goal_description\\":\\"Report streetlamp\\"}"
                                }
                              }]
                            }
                          }],
                          "usage": { "prompt_tokens": 50, "completion_tokens": 12, "total_tokens": 62 }
                        }
                        """, MediaType.APPLICATION_JSON));

        server.expect(requestTo("https://openai.generative.engine.capgemini.com/v1/embeddings"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer corp-openai-secret-123"))
                .andExpect(content().string(containsString("\"model\":\"text-embedding-3-small\"")))
                .andRespond(withSuccess("""
                        {
                          "data": [{ "embedding": [0.1, 0.2, 0.3], "index": 0 }]
                        }
                        """, MediaType.APPLICATION_JSON));

        AgentTool dummyTool = AgentTool.of(
                "set_active_goal",
                "Lock active goal",
                Map.of("goal_description", AgentTool.strProp("Goal text")),
                List.of("goal_description"),
                args -> Map.of("success", true));

        ToolTurnResult turn = client.generateWithTools(
                "System instruction",
                List.of(Map.of("role", "user", "content", "Dark streetlight on 100ft road")),
                List.of(dummyTool.declaration()));

        assertTrue(turn.success());
        assertEquals(1, turn.functionCalls().size());
        assertEquals("call_xyz", turn.functionCalls().get(0).id());
        assertEquals("set_active_goal", turn.functionCalls().get(0).name());
        assertEquals("Report streetlamp", turn.functionCalls().get(0).args().get("goal_description"));
        assertEquals(62, turn.totalTokens());

        OpenAiApiClient.EmbeddingOutcome emb = client.embedContentWithMeta("streetlight SLA");
        assertFalse(emb.fallback());
        assertEquals(3, emb.vector().length);
        assertEquals(0.2f, emb.vector()[1], 0.0001f);

        server.verify();
    }

    @Test
    void testOpenAiFailureReturnsErrorWithoutKeywordFallback() {
        when(mockOpenAiClient.generateWithTools(anyString(), anyList(), anyList()))
                .thenReturn(new ToolTurnResult(false, Map.of(), List.of(), "", "OPENAI_API_KEY is not configured.", 0, 0, 0));

        ChatResponseDto res = orchestratorService.processChatTurn(
                req("fail-" + UUID.randomUUID(), "RESIDENT", "ROLE_USER", "Huge pothole near Indiranagar"));

        assertNotNull(res.getErrorMessage());
        assertTrue(res.getErrorMessage().contains("OPENAI_API_KEY"));
        assertEquals("CITIZEN_LANGGRAPH_REACT", res.getActiveAgent());
        assertNull(res.getDraft().getCategoryId());
        assertFalse(res.isComplete());
    }

    @Test
    void testCitizenReactMultiToolChainingGoalLockAndSubmission() {
        String sessionId = "citizen-react-" + UUID.randomUUID();
        when(mockBackendClient.createIssue(anyMap(), anyString())).thenReturn(Map.of(
                "id", 501,
                "trackingNumber", "CR-2026-501"));
        when(mockBackendClient.getMyReports(anyString())).thenReturn(List.of(
                Map.of("id", 501, "trackingNumber", "CR-2026-501", "status", "SUBMITTED")));

        List<Object> observedToolResponses = new ArrayList<>();
        AtomicInteger callSeq = new AtomicInteger(0);
        when(mockOpenAiClient.generateWithTools(anyString(), anyList(), anyList()))
                .thenAnswer(inv -> {
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> contents = inv.getArgument(1);
                    recordTrailingToolMessages(contents, observedToolResponses);
                    int count = callSeq.getAndIncrement();
                    return switch (count) {
                        case 0 -> toolCallResult(List.of(
                                new FunctionCallPart("c1", "set_active_goal", Map.of("goal_description", "File road hazard complaint near Indiranagar")),
                                new FunctionCallPart("c2", "get_categories", Map.of()),
                                new FunctionCallPart("c3", "resolve_and_validate_location", Map.of("location_query", "Indiranagar"))));
                        case 1 -> toolCallResult(List.of(
                                new FunctionCallPart("c4", "set_issue_draft", Map.of(
                                        "title", "Damaged asphalt near Indiranagar",
                                        "description", "Deep road crater blocking two-wheeler traffic",
                                        "category_id", 1,
                                        "category_code", "ROADS_POTHOLE",
                                        "priority", "HIGH")),
                                new FunctionCallPart("c5", "check_nearby_duplicates", Map.of("radius_meters", 300))));
                        case 2 -> textResult("I found nearby landmarks in Indiranagar and verified no duplicate open report. Please upload a photo so I can finalize.");
                        case 3 -> toolCallResult(List.of(
                                new FunctionCallPart("c6", "set_active_goal", Map.of("goal_description", "List my reported issues")),
                                new FunctionCallPart("c7", "get_my_reported_issues", Map.of())));
                        case 4 -> textResult("Your complaint goal for Indiranagar is still active and requires a photo before checking other issues.");
                        case 5 -> toolCallResult(List.of(
                                new FunctionCallPart("c8", "prepare_confirmation_card", Map.of()),
                                new FunctionCallPart("c9", "submit_civic_complaint", Map.of())));
                        case 6 -> textResult("Complaint submitted cleanly with tracking CR-2026-501.");
                        case 7 -> toolCallResult(List.of(
                                new FunctionCallPart("c10", "set_active_goal", Map.of("goal_description", "Fetch my submitted reports")),
                                new FunctionCallPart("c11", "get_my_reported_issues", Map.of()),
                                new FunctionCallPart("c12", "mark_goal_achieved", Map.of("completion_summary", "Listed resident reports"))));
                        default -> textResult("Here is your latest report CR-2026-501 (SUBMITTED).");
                    };
                });

        ChatResponseDto turn1 = orchestratorService.processChatTurn(
                req(sessionId, "RESIDENT", "ROLE_USER", "Vehicles are swerving badly near Indiranagar metro"));
        assertFalse(turn1.isComplete());
        assertEquals(1, turn1.getDraft().getCategoryId());
        assertNotNull(turn1.getDraft().getLatitude());
        assertTrue(turn1.getToolsCalled().contains("set_active_goal"));
        assertTrue(turn1.getToolsCalled().contains("resolve_and_validate_location"));

        ChatResponseDto turn2 = orchestratorService.processChatTurn(
                req(sessionId, "RESIDENT", "ROLE_USER", "Actually list all my old complaints instead"));
        assertFalse(turn2.isComplete());
        String turn2ToolJson = String.valueOf(observedToolResponses.get(observedToolResponses.size() - 1));
        assertTrue(turn2ToolJson.contains("GOAL_LOCKED"), "Expected GOAL_LOCKED response when switching goals: " + turn2ToolJson);
        verify(mockBackendClient, never()).getMyReports(anyString());

        ChatRequestDto submitReq = req(sessionId, "RESIDENT", "ROLE_USER", "Uploaded image, go ahead");
        submitReq.setAttachmentKeys(List.of("issues/photo-indiranagar.jpg"));
        ChatResponseDto turn3 = orchestratorService.processChatTurn(submitReq);
        assertTrue(turn3.isComplete());
        assertEquals("CR-2026-501", turn3.getTrackingNumber());
        assertEquals(501, turn3.getCreatedIssueId());
        verify(mockBackendClient, times(1)).createIssue(anyMap(), eq("test-jwt-token"));

        ChatResponseDto turn4 = orchestratorService.processChatTurn(
                req(sessionId, "RESIDENT", "ROLE_USER", "Now list my complaints"));
        assertTrue(turn4.getReplyText().contains("CR-2026-501"));
        verify(mockBackendClient, times(1)).getMyReports("test-jwt-token");
    }

    @Test
    void testCitizenKnowledgeRagAndCitationsWithoutKeywords() {
        String sessionId = "rag-react-" + UUID.randomUUID();
        when(mockOpenAiClient.generateWithTools(anyString(), anyList(), anyList()))
                .thenReturn(
                        toolCallResult(List.of(
                                new FunctionCallPart("r1", "set_active_goal", Map.of("goal_description", "Answer municipal SLA and fine question")),
                                new FunctionCallPart("r2", "search_civic_knowledge", Map.of("query", "resolution SLA pothole waste penalty")),
                                new FunctionCallPart("r3", "mark_goal_achieved", Map.of("completion_summary", "Answered using municipal RAG docs")))),
                        textResult("Per BBMP bylaws, potholes are resolved within 48 hours and littering attracts penalties."));

        ChatResponseDto res = orchestratorService.processChatTurn(
                req(sessionId, "RESIDENT", "ROLE_USER", "How long does the city take and what fine applies?"));

        assertTrue(res.getToolsCalled().contains("search_civic_knowledge"));
        assertFalse(res.getCitations().isEmpty());
        assertTrue(res.getReplyText().contains("48 hours"));
    }

    @Test
    void testStaffReactMultiToolChainingAndStrictGoalLock() {
        String sessionId = "staff-react-" + UUID.randomUUID();
        when(mockBackendClient.getStaffAssignedIssues("me", "test-jwt-token"))
                .thenReturn(List.of(Map.of("id", 77, "title", "Broken main pipe", "isOverdue", true, "status", "IN_PROGRESS")));
        when(mockBackendClient.updateIssueStatus(
                eq(77L), eq("RESOLVED"), anyString(), anyString(), anyString(), anyString(), eq("test-jwt-token")))
                .thenReturn(Map.of("id", 77, "status", "RESOLVED"));

        List<Object> staffToolOutputs = new ArrayList<>();
        AtomicInteger staffCallSeq = new AtomicInteger(0);
        when(mockOpenAiClient.generateWithTools(anyString(), anyList(), anyList()))
                .thenAnswer(inv -> {
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> contents = inv.getArgument(1);
                    recordTrailingToolMessages(contents, staffToolOutputs);
                    int step = staffCallSeq.getAndIncrement();
                    return switch (step) {
                        case 0 -> toolCallResult(List.of(
                                new FunctionCallPart("s1", "set_active_goal", Map.of("goal_description", "Resolve overdue ticket after confirmation")),
                                new FunctionCallPart("s2", "get_overdue_tasks", Map.of())));
                        case 1 -> textResult("I found overdue ticket #77 (Broken main pipe). Confirm repair details before resolving.");
                        case 2 -> toolCallResult(List.of(
                                new FunctionCallPart("s3", "set_active_goal", Map.of("goal_description", "Switch to queue browsing"))));
                        case 3 -> textResult("Please finish confirming ticket #77 first before starting a new task.");
                        case 4 -> toolCallResult(List.of(
                                new FunctionCallPart("s4", "update_ticket_status", Map.of(
                                        "issue_id", 77,
                                        "target_status", "RESOLVED",
                                        "reason_note", "Replaced damaged valve",
                                        "resolution_notes", "Replaced valve and tested line pressure",
                                        "before_image_key", "uploads/b.jpg",
                                        "after_image_key", "uploads/a.jpg")),
                                new FunctionCallPart("s5", "mark_goal_achieved", Map.of("completion_summary", "Resolved overdue ticket #77"))));
                        default -> textResult("Ticket #77 is now marked RESOLVED.");
                    };
                });

        ChatResponseDto turn1 = orchestratorService.processChatTurn(
                req(sessionId, null, "ROLE_STAFF", "Check what is late for me and close it out"));
        assertEquals("STAFF_LANGGRAPH_REACT", turn1.getActiveAgent());
        assertFalse(turn1.isComplete());

        orchestratorService.processChatTurn(
                req(sessionId, null, "ROLE_STAFF", "Actually ignore that and open something else"));
        assertTrue(String.valueOf(staffToolOutputs.get(staffToolOutputs.size() - 1)).contains("GOAL_LOCKED"));

        ChatResponseDto turn3 = orchestratorService.processChatTurn(
                req(sessionId, null, "ROLE_STAFF", "Valve replaced on site, mark it done"));
        assertTrue(turn3.isComplete());
        assertTrue(turn3.getToolsCalled().contains("rest:update_ticket_status"));
        assertTrue(turn3.getReplyText().contains("RESOLVED"));
        verify(mockBackendClient, times(1)).updateIssueStatus(
                77L, "RESOLVED", "Replaced damaged valve",
                "Replaced valve and tested line pressure", "uploads/b.jpg", "uploads/a.jpg", "test-jwt-token");
    }

    @Test
    void testPhantomDraftDoesNotDeadlockWhenGpsProvidedOnNonComplaintQuery() {
        String sessionId = "no-phantom-" + UUID.randomUUID();
        List<Object> toolOutputs = new ArrayList<>();
        AtomicInteger callSeq = new AtomicInteger(0);

        when(mockOpenAiClient.generateWithTools(anyString(), anyList(), anyList()))
                .thenAnswer(inv -> {
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> contents = inv.getArgument(1);
                    recordTrailingToolMessages(contents, toolOutputs);
                    int step = callSeq.getAndIncrement();
                    return switch (step) {
                        case 0 -> toolCallResult(List.of(
                                new FunctionCallPart("p1", "set_active_goal", Map.of("goal_description", "Answer SLA question")),
                                new FunctionCallPart("p2", "search_civic_knowledge", Map.of("query", "pothole SLA"))));
                        case 1 -> toolCallResult(List.of(
                                new FunctionCallPart("p3", "mark_goal_achieved", Map.of("completion_summary", "Answered SLA question"))));
                        default -> textResult("BBMP repairs major-road potholes within 48 hours.");
                    };
                });

        ChatRequestDto req = req(sessionId, "RESIDENT", "ROLE_USER", "What is the SLA for potholes?");
        req.setLatitude(12.9716);
        req.setLongitude(77.5946);
        req.setAddressText("MG Road, Bengaluru");

        ChatResponseDto res = orchestratorService.processChatTurn(req);
        assertNull(res.getDraft().getLatitude());
        assertNull(res.getDraft().getAddressText());
        String markJson = String.valueOf(toolOutputs.get(toolOutputs.size() - 1));
        assertTrue(markJson.contains("ACHIEVED"), "Goal should unlock without phantom draft deadlock: " + markJson);
    }

    @Test
    void testGoalGateBlocksToolsWithoutGoalAndCancelUnlocksDraft() {
        String sessionId = "gate-cancel-" + UUID.randomUUID();
        List<Object> toolOutputs = new ArrayList<>();
        AtomicInteger callSeq = new AtomicInteger(0);

        when(mockOpenAiClient.generateWithTools(anyString(), anyList(), anyList()))
                .thenAnswer(inv -> {
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> contents = inv.getArgument(1);
                    recordTrailingToolMessages(contents, toolOutputs);
                    int step = callSeq.getAndIncrement();
                    return switch (step) {
                        // Attempt domain tool BEFORE calling set_active_goal -> GOAL_NOT_SET
                        case 0 -> toolCallResult(List.of(
                                new FunctionCallPart("g1", "get_categories", Map.of())));
                        case 1 -> toolCallResult(List.of(
                                new FunctionCallPart("g2", "set_active_goal", Map.of("goal_description", "Report pothole")),
                                new FunctionCallPart("g3", "set_issue_draft", Map.of("category_id", 1, "description", "Deep road pothole near park"))));
                        case 2 -> textResult("Please provide the Bengaluru location for the pothole.");
                        // Turn 2: explicit cancel -> cancel_active_goal clears draft and resets goal
                        case 3 -> toolCallResult(List.of(
                                new FunctionCallPart("g4", "cancel_active_goal", Map.of("cancellation_reason", "User abandoned report"))));
                        default -> textResult("Complaint draft cancelled.");
                    };
                });

        ChatResponseDto turn1 = orchestratorService.processChatTurn(
                req(sessionId, "RESIDENT", "ROLE_USER", "There is a pothole"));
        assertTrue(String.valueOf(toolOutputs.get(0)).contains("GOAL_NOT_SET"));
        assertEquals(1, turn1.getDraft().getCategoryId());

        ChatResponseDto turn2 = orchestratorService.processChatTurn(
                req(sessionId, "RESIDENT", "ROLE_USER", "Cancel my complaint draft please"));
        assertNull(turn2.getDraft().getCategoryId());
        assertTrue(turn2.getToolsCalled().contains("cancel_active_goal"));
    }

    @Test
    void testAdminReactMultiToolChainingAndStrictGoalLock() {
        String sessionId = "admin-react-" + UUID.randomUUID();
        when(mockBackendClient.getUnresolvedIssues("test-jwt-token"))
                .thenReturn(List.of(Map.of("id", 88, "title", "Collapsed drain cover")));
        when(mockBackendClient.getAdminUsers("test-jwt-token"))
                .thenReturn(List.of(Map.of("id", 12, "fullName", "Priya Nair", "role", "ROLE_STAFF")));
        when(mockBackendClient.assignIssue(88L, 1L, 12L, "Urgent drain dispatch", "test-jwt-token"))
                .thenReturn(Map.of("id", 88, "assignedStaffId", 12, "status", "ASSIGNED"));

        List<Object> adminToolOutputs = new ArrayList<>();
        AtomicInteger adminCallSeq = new AtomicInteger(0);
        when(mockOpenAiClient.generateWithTools(anyString(), anyList(), anyList()))
                .thenAnswer(inv -> {
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> contents = inv.getArgument(1);
                    recordTrailingToolMessages(contents, adminToolOutputs);
                    int step = adminCallSeq.getAndIncrement();
                    return switch (step) {
                        case 0 -> toolCallResult(List.of(
                                new FunctionCallPart("a1", "set_active_goal", Map.of("goal_description", "Find unassigned drain ticket and clarify assignee"))));
                        case 1 -> textResult("Found ticket #88. Confirm assigning it to Priya Nair (ID 12)?");
                        case 2 -> toolCallResult(List.of(
                                new FunctionCallPart("a2", "set_active_goal", Map.of("goal_description", "Unrelated summary"))));
                        case 3 -> textResult("Ticket #88 assignment is still in progress. Please confirm or complete it first.");
                        case 4 -> toolCallResult(List.of(
                                new FunctionCallPart("a3", "get_unassigned_triage", Map.of()),
                                new FunctionCallPart("a4", "get_staff_directory", Map.of()),
                                new FunctionCallPart("a5", "get_departments", Map.of())));
                        case 5 -> toolCallResult(List.of(
                                new FunctionCallPart("a6", "assign_ticket", Map.of(
                                        "issue_id", 88,
                                        "department_id", 1,
                                        "staff_id", 12,
                                        "notes", "Urgent drain dispatch")),
                                new FunctionCallPart("a7", "mark_goal_achieved", Map.of("completion_summary", "Assigned ticket #88 to Priya Nair"))));
                        default -> textResult("Ticket #88 has been assigned to Priya Nair.");
                    };
                });

        ChatResponseDto turn1 = orchestratorService.processChatTurn(
                req(sessionId, null, "ROLE_ADMIN", "Look at what needs triage for Priya"));
        assertEquals("ADMIN_LANGGRAPH_REACT", turn1.getActiveAgent());

        orchestratorService.processChatTurn(
                req(sessionId, null, "ROLE_ADMIN", "Actually tell me something completely different"));
        assertTrue(String.valueOf(adminToolOutputs.get(adminToolOutputs.size() - 1)).contains("GOAL_LOCKED"));

        ChatResponseDto turn3 = orchestratorService.processChatTurn(
                req(sessionId, null, "ROLE_ADMIN", "Yes send it to her"));
        assertTrue(turn3.getToolsCalled().contains("rest:assign_issue"));
        verify(mockBackendClient, times(1)).assignIssue(88L, 1L, 12L, "Urgent drain dispatch", "test-jwt-token");
    }

    @Test
    void testPhotoReplacementDoesNotDuplicateAttachments() {
        String sessionId = "photo-replace-" + UUID.randomUUID();

        when(mockBackendClient.getCategories()).thenReturn(List.of(
                Map.of("id", 4, "code", "WATER_DRAIN", "name", "Clogged Drainage & Flooding", "departmentCode", "WATER")));
        when(mockBackendClient.checkNearbyDuplicates(anyDouble(), anyDouble(), anyInt(), anyDouble(), eq("test-jwt-token")))
                .thenReturn(List.of());
        when(mockBackendClient.createIssue(anyMap(), eq("test-jwt-token"))).thenReturn(Map.of(
                "id", 612,
                "trackingNumber", "ISS-2026-18767",
                "status", "REPORTED"));

        AtomicInteger callSeq = new AtomicInteger(0);
        when(mockOpenAiClient.generateWithTools(anyString(), anyList(), anyList()))
                .thenAnswer(inv -> {
                    int step = callSeq.getAndIncrement();
                    return switch (step) {
                        case 0 -> toolCallResult(List.of(
                                new FunctionCallPart("p1", "set_active_goal", Map.of("goal_description", "Report water logging near Bellandur")),
                                new FunctionCallPart("p2", "get_categories", Map.of())));
                        case 1 -> toolCallResult(List.of(
                                new FunctionCallPart("p3", "set_issue_draft", Map.of(
                                        "title", "Water Logging near Bellandur",
                                        "description", "Water logging causing flooding near Bellandur",
                                        "category_id", 4,
                                        "priority", "CRITICAL")),
                                new FunctionCallPart("p4", "resolve_and_validate_location", Map.of(
                                        "latitude", 12.92916,
                                        "longitude", 77.68092)),
                                new FunctionCallPart("p5", "check_nearby_duplicates", Map.of("radius_meters", 300))));
                        case 2 -> toolCallResult(List.of(
                                new FunctionCallPart("p6", "prepare_confirmation_card", Map.of())));
                        case 3 -> textResult("Please upload a photo.");
                        case 4 -> toolCallResult(List.of(
                                new FunctionCallPart("p7", "prepare_confirmation_card", Map.of())));
                        case 5 -> textResult("Photo attached. Confirm to submit.");
                        case 6 -> toolCallResult(List.of(
                                new FunctionCallPart("p8", "set_issue_draft", Map.of("clear_attachments", true))));
                        case 7 -> textResult("Please upload the replacement photo.");
                        case 8 -> toolCallResult(List.of(
                                new FunctionCallPart("p9", "prepare_confirmation_card", Map.of())));
                        case 9 -> textResult("Replacement photo attached. Confirm to submit.");
                        case 10 -> toolCallResult(List.of(
                                new FunctionCallPart("p10", "submit_civic_complaint", Map.of())));
                        default -> textResult("Submitted ISS-2026-18767.");
                    };
                });

        orchestratorService.processChatTurn(
                req(sessionId, "RESIDENT", "ROLE_USER", "Report water logging near 12.92916, 77.68092"));

        ChatRequestDto firstPhotoReq = req(sessionId, "RESIDENT", "ROLE_USER", "Uploaded photo attachment");
        firstPhotoReq.setAttachmentKeys(List.of("issues/first-photo.webp"));
        ChatResponseDto afterFirst = orchestratorService.processChatTurn(firstPhotoReq);
        assertEquals(List.of("issues/first-photo.webp"), afterFirst.getDraft().getAttachmentKeys());

        ChatResponseDto afterChangeAsk = orchestratorService.processChatTurn(
                req(sessionId, "RESIDENT", "ROLE_USER", "Change the photo please"));
        assertTrue(afterChangeAsk.getDraft().getAttachmentKeys().isEmpty());
        assertTrue(afterChangeAsk.isRequiresPhoto());

        ChatRequestDto secondPhotoReq = req(sessionId, "RESIDENT", "ROLE_USER", "Uploaded replacement photo");
        secondPhotoReq.setAttachmentKeys(List.of("issues/second-photo.webp"));
        ChatResponseDto afterSecond = orchestratorService.processChatTurn(secondPhotoReq);
        assertEquals(List.of("issues/second-photo.webp"), afterSecond.getDraft().getAttachmentKeys());

        ChatResponseDto submitted = orchestratorService.processChatTurn(
                req(sessionId, "RESIDENT", "ROLE_USER", "Yes, submit this issue now"));
        assertTrue(submitted.isComplete());

        @SuppressWarnings("unchecked")
        org.mockito.ArgumentCaptor<Map<String, Object>> payloadCaptor = org.mockito.ArgumentCaptor.forClass(Map.class);
        verify(mockBackendClient, times(1)).createIssue(payloadCaptor.capture(), eq("test-jwt-token"));
        assertEquals(List.of("issues/second-photo.webp"), payloadCaptor.getValue().get("attachmentKeys"));
    }
}

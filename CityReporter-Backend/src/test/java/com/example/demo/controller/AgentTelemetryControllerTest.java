package com.example.demo.controller;

import com.example.demo.dto.request.AgentTelemetryRequest;
import com.example.demo.dto.response.ApiResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class AgentTelemetryControllerTest {

    @Test
    void testLogAgentTelemetrySuccessfully() {
        AgentTelemetryController controller = new AgentTelemetryController(null);

        AgentTelemetryRequest request = new AgentTelemetryRequest();
        request.setSessionId("session-blr-1234");
        request.setActiveAgent("ROADS_AGENT");
        request.setModel("gemini-2.0-flash-lite");
        request.setAction("DIAGNOSTIC_SLOT_FILLING");
        request.setPromptTokens(142);
        request.setCompletionTokens(68);
        request.setTotalTokens(210);
        request.setToolsCalled(List.of("extract_road_diagnostics", "check_nearby_duplicates", "bengaluru_geofence_validator"));
        request.setDurationMs(285);

        ResponseEntity<ApiResponse<Map<String, Object>>> response = controller.logAgentTelemetry(request);

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().isSuccess());
        assertEquals("session-blr-1234", response.getBody().getData().get("sessionId"));
        assertEquals(210, response.getBody().getData().get("totalTokens"));
        assertEquals(3, response.getBody().getData().get("toolsCount"));
    }

    @Test
    void testGetUnresolvedIssuesForAgent() {
        com.example.demo.service.IssueService issueService = org.mockito.Mockito.mock(com.example.demo.service.IssueService.class);
        com.example.demo.dto.response.IssueSummaryDto dto = new com.example.demo.dto.response.IssueSummaryDto();
        dto.setId(101L);
        dto.setTrackingNumber("BLR-20261018-001");
        dto.setTitle("Open Pothole on 80ft road");
        dto.setStatus(com.example.demo.model.IssueStatus.REPORTED);

        org.mockito.Mockito.when(issueService.getUnresolvedOpenIssues()).thenReturn(List.of(dto));

        AgentTelemetryController controller = new AgentTelemetryController(issueService);
        ResponseEntity<ApiResponse<List<com.example.demo.dto.response.IssueSummaryDto>>> response =
                controller.getUnresolvedIssuesForAgent();

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().isSuccess());
        assertEquals(1, response.getBody().getData().size());
        assertEquals("BLR-20261018-001", response.getBody().getData().get(0).getTrackingNumber());
    }
}

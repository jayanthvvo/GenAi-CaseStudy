package com.example.demo.controller;

import com.example.demo.dto.request.AgentTelemetryRequest;
import com.example.demo.dto.response.ApiResponse;
import com.example.demo.dto.response.IssueSummaryDto;
import com.example.demo.service.IssueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/agent")
@Tag(name = "AI Agent Telemetry", description = "Endpoints for logging LangGraph multi-agent tokens, tool calls, and agent data queries")
public class AgentTelemetryController {

    private static final Logger log = LoggerFactory.getLogger("com.example.demo.ai.AgentTelemetry");
    private final IssueService issueService;

    public AgentTelemetryController(IssueService issueService) {
        this.issueService = issueService;
    }

    @GetMapping("/issues/unresolved")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Operation(summary = "Get unresolved open issues across departments for AI assistant dispatch")
    public ResponseEntity<ApiResponse<List<IssueSummaryDto>>> getUnresolvedIssuesForAgent() {
        List<IssueSummaryDto> issues = issueService != null ? issueService.getUnresolvedOpenIssues() : List.of();
        return ResponseEntity.ok(ApiResponse.ok("Retrieved " + issues.size() + " unresolved open issues", issues));
    }

    @PostMapping("/telemetry")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Log agent execution telemetry, token consumption, and invoked tools")
    public ResponseEntity<ApiResponse<Map<String, Object>>> logAgentTelemetry(@RequestBody AgentTelemetryRequest request) {
        String toolsFormatted = (request.getToolsCalled() == null || request.getToolsCalled().isEmpty())
                ? "None"
                : sanitizeLog(String.join(", ", request.getToolsCalled()));

        int toolCount = request.getToolsCalled() != null ? request.getToolsCalled().size() : 0;

        // Display in Spring Boot console (sanitized against CRLF log injection)
        log.info("\n" +
                "================================================================================\n" +
                "🤖 [AI AGENT TELEMETRY] Session: {}\n" +
                "--------------------------------------------------------------------------------\n" +
                "• Active Sub-Agent  : {}\n" +
                "• Model Used        : {}\n" +
                "• Action / Stage    : {}\n" +
                "• Tools Invoked ({}) : [{}]\n" +
                "• Token Consumption : Prompt: {} | Completion: {} | TOTAL: {} tokens\n" +
                "• Execution Latency : {} ms\n" +
                "================================================================================",
                sanitizeLog(request.getSessionId()),
                sanitizeLog(request.getActiveAgent()),
                sanitizeLog(request.getModel()),
                sanitizeLog(request.getAction() != null ? request.getAction() : "CHAT_TURN"),
                toolCount,
                toolsFormatted,
                request.getPromptTokens(),
                request.getCompletionTokens(),
                request.getTotalTokens(),
                request.getDurationMs()
        );

        return ResponseEntity.ok(ApiResponse.ok("Agent telemetry logged successfully", Map.of(
                "sessionId", request.getSessionId() != null ? sanitizeLog(request.getSessionId()) : "",
                "totalTokens", request.getTotalTokens(),
                "toolsCount", toolCount
        )));
    }

    private String sanitizeLog(String input) {
        return input == null ? "" : input.replaceAll("[\\r\\n\\t]", " ");
    }
}

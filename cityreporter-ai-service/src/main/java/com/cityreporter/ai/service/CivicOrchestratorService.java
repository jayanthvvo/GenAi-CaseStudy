package com.cityreporter.ai.service;

import com.cityreporter.ai.dto.ChatRequestDto;
import com.cityreporter.ai.dto.ChatResponseDto;
import com.cityreporter.ai.graph.CivicLangGraphOrchestrator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Primary Civic Orchestrator Service.
 * Routes role personas and executes conversational turns via LangGraph for Java (langgraph4j)
 * and Spring AI RAG knowledge services.
 */
@Service
public class CivicOrchestratorService {

    private static final Logger log = LoggerFactory.getLogger(CivicOrchestratorService.class);

    private final CivicLangGraphOrchestrator langGraphOrchestrator;
    private final StaffAgentService staffAgentService;
    private final AdminAgentService adminAgentService;

    public CivicOrchestratorService(
            CivicLangGraphOrchestrator langGraphOrchestrator,
            StaffAgentService staffAgentService,
            AdminAgentService adminAgentService) {
        this.langGraphOrchestrator = langGraphOrchestrator;
        this.staffAgentService = staffAgentService;
        this.adminAgentService = adminAgentService;
    }

    public ChatResponseDto processResidentTurn(ChatRequestDto request) {
        request.setPersona("RESIDENT");
        return langGraphOrchestrator.processTurn(request);
    }

    public ChatResponseDto processStaffTurn(ChatRequestDto request) {
        request.setPersona("STAFF");
        return staffAgentService.processStaffTurn(request);
    }

    public ChatResponseDto processAdminTurn(ChatRequestDto request) {
        request.setPersona("ADMIN");
        return adminAgentService.processAdminTurn(request);
    }

    public ChatResponseDto processChatTurn(ChatRequestDto request) {
        String persona = request.getPersona();
        String callerRole = request.getUserRole();

        // Explicit Persona Routing (chosen by copilot surface / endpoint)
        if ("STAFF".equalsIgnoreCase(persona)) {
            return staffAgentService.processStaffTurn(request);
        }
        if ("ADMIN".equalsIgnoreCase(persona)) {
            return adminAgentService.processAdminTurn(request);
        }
        if ("RESIDENT".equalsIgnoreCase(persona) || "CITIZEN".equalsIgnoreCase(persona)) {
            return langGraphOrchestrator.processTurn(request);
        }

        // Role-based routing when explicit persona is not specified (zero keyword heuristics)
        if ("ROLE_STAFF".equalsIgnoreCase(callerRole)) {
            return staffAgentService.processStaffTurn(request);
        }
        if ("ROLE_ADMIN".equalsIgnoreCase(callerRole)) {
            return adminAgentService.processAdminTurn(request);
        }

        return langGraphOrchestrator.processTurn(request);
    }

    public boolean isSessionOwnedBy(String sessionId, Long userId) {
        if (userId == null || sessionId == null || sessionId.isBlank()) {
            return true;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("^(?:civic|staff|admin)-u(\\d+)-", java.util.regex.Pattern.CASE_INSENSITIVE)
                .matcher(sessionId.trim());
        if (m.find()) {
            try {
                if (!userId.equals(Long.parseLong(m.group(1)))) {
                    return false;
                }
            } catch (NumberFormatException ignored) {}
        }
        return langGraphOrchestrator.isSessionOwnedBy(sessionId, userId)
                && staffAgentService.isSessionOwnedBy(sessionId, userId)
                && adminAgentService.isSessionOwnedBy(sessionId, userId);
    }

    public void clearSession(String sessionId) {
        langGraphOrchestrator.clearSession(sessionId);
        staffAgentService.clearSession(sessionId);
        adminAgentService.clearSession(sessionId);
    }
}

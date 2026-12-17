package com.cityreporter.ai;

import com.cityreporter.ai.guardrails.CivicGuardrailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CivicGuardrailServiceTest {

    private CivicGuardrailService guardrailService;

    @BeforeEach
    void setUp() {
        guardrailService = new CivicGuardrailService();
    }

    @Test
    void testExplicitOutOfDomainQueriesBlocked() {
        String[] outOfDomainSamples = {
                "what is spring",
                "what is springboot",
                "what is spring boot",
                "can you explain spring boot framework?",
                "explain spring",
                "spring framework",
                "write a python script to reverse a string",
                "how to use docker and kubernetes in production",
                "who won the cricket world cup?",
                "tell me a funny joke",
                "what is photosynthesis?",
                "how to make chicken biryani",
                "what is the capital of France?",
                "should I buy bitcoin today?",
                "diagnose my fever symptoms"
        };

        for (String q : outOfDomainSamples) {
            assertTrue(guardrailService.isOutOfDomain(q, "ORCHESTRATOR", false),
                    "Expected '" + q + "' to be blocked by guardrail");
            assertTrue(guardrailService.isOutOfDomain(q, "ADMIN_EXECUTIVE_COPILOT", false),
                    "Expected '" + q + "' to be blocked by admin guardrail");
        }
    }

    @Test
    void testCivicDomainQueriesAllowed() {
        String[] civicSamples = {
                "What is the official SLA for BBMP to fix a pothole on an arterial road?",
                "There is a deep pothole on 80ft road Koramangala",
                "Streetlight flickering on 100ft road Indiranagar",
                "Garbage dump overflowing near bus shelter in HSR Layout",
                "Water supply pipe burst in Whitefield",
                "What are the rules for waste segregation in BBMP?",
                "BESCOM helpline number for live wire emergency",
                "What is the buffer zone rule for Bellandur lake?",
                "What are all the issues which are not resolved and opened",
                "Who am I?",
                "Namaskara!",
                "Hello good morning",
                "Is Gemini working?",
                "12.9352, 77.6245",
                "What is the location of 12.9716, 77.5946?",
                "Change location to Indiranagar",
                "Change priority to critical"
        };

        for (String q : civicSamples) {
            assertFalse(guardrailService.isOutOfDomain(q, "ORCHESTRATOR", false),
                    "Expected civic query '" + q + "' to NOT be blocked");
        }

        String[] adminStaffSamples = {
                "show staff directory",
                "dashboard",
                "analytics",
                "overdue issues",
                "unassigned triage",
                "assign ticket #14 to Robert Vance",
                "my tasks",
                "claim ticket #14",
                "mark ticket #14 in progress"
        };

        for (String q : adminStaffSamples) {
            assertFalse(guardrailService.isOutOfDomain(q, "ADMIN_EXECUTIVE_COPILOT", false),
                    "Expected admin/staff query '" + q + "' to NOT be blocked");
        }
    }

    @Test
    void testSubagentDiagnosticAnswersNotBlocked() {
        assertFalse(guardrailService.isOutOfDomain("about 4 inches deep", "ROADS_AGENT", true));
        assertFalse(guardrailService.isOutOfDomain("middle lane near junction", "ROADS_AGENT", true));
        assertFalse(guardrailService.isOutOfDomain("pole tag LP-14", "ELECTRICAL_AGENT", true));
        assertFalse(guardrailService.isOutOfDomain("clean drinking water", "WATER_AGENT", true));
        assertFalse(guardrailService.isOutOfDomain("yes confirm", "CONFIRMATION_NODE", true));

        // Explicit out-of-domain terms must still be blocked even inside sub-agents
        assertTrue(guardrailService.isOutOfDomain("what is springboot", "ROADS_AGENT", true));
    }
}

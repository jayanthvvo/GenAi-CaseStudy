package com.cityreporter.ai;

import com.cityreporter.ai.client.OpenAiApiClient;
import com.cityreporter.ai.rag.CivicRagService;
import com.cityreporter.ai.rag.SpringAiOpenAiEmbeddingModel;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CivicRagServiceTest {

    private CivicRagService ragService;

    @BeforeEach
    void setUp() {
        ObjectMapper mapper = new ObjectMapper();
        OpenAiApiClient openAiClient = new OpenAiApiClient(RestClient.builder().build(), mapper);
        SpringAiOpenAiEmbeddingModel embeddingModel = new SpringAiOpenAiEmbeddingModel(openAiClient);
        ragService = new CivicRagService(embeddingModel);
        ragService.init();
    }

    @Test
    void testCivicKnowledgeIntentDetection() {
        assertTrue(ragService.isCivicKnowledgeQuery("What is the SLA for pothole repair on major roads?"));
        assertTrue(ragService.isCivicKnowledgeQuery("How much is the fine for dumping garbage on footpath?"));
        assertTrue(ragService.isCivicKnowledgeQuery("What are the rules for waste segregation?"));
        assertTrue(ragService.isCivicKnowledgeQuery("What is the buffer zone rule for Bellandur lake?"));
        assertTrue(ragService.isCivicKnowledgeQuery("BESCOM helpline number for live wire emergency"));
        assertTrue(ragService.isCivicKnowledgeQuery("How long does BWSSB take to fix water pipe burst?"));
        assertTrue(ragService.isCivicKnowledgeQuery("What are the official municipal resolution SLAs and penalty bylaws?"));

        assertFalse(ragService.isCivicKnowledgeQuery("Hello good morning"));
        assertFalse(ragService.isCivicKnowledgeQuery("I want to see my issues"));
    }

    @Test
    void testSpringAiVectorStoreRetrieval() {
        List<Document> roadChunks = ragService.retrieveCivicKnowledge("pothole repair SLA major roads", 2);
        assertFalse(roadChunks.isEmpty());
        assertTrue(roadChunks.stream().anyMatch(c -> c.getText().toLowerCase().contains("pothole") || c.getText().contains("48 hours")));

        List<Document> fineChunks = ragService.retrieveCivicKnowledge("fine for dumping garbage or debris", 2);
        assertFalse(fineChunks.isEmpty());
        assertTrue(fineChunks.stream().anyMatch(c -> c.getText().toLowerCase().contains("fine") || c.getText().contains("500")));

        List<Document> overviewChunks = ragService.retrieveCivicKnowledge("What are the official municipal resolution SLAs and penalty bylaws?", 5);
        assertFalse(overviewChunks.isEmpty());
        assertTrue(overviewChunks.stream().anyMatch(c -> String.valueOf(c.getMetadata().get("source")).contains("bbmp_solid_waste")));
        assertTrue(overviewChunks.stream().anyMatch(c -> String.valueOf(c.getMetadata().get("source")).contains("bbmp_citizen_charter")));
    }
}

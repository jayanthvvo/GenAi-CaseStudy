package com.example.demo.service;

import com.example.demo.dto.request.SaveChatMessageRequest;
import com.example.demo.dto.request.SaveChatTurnRequest;
import com.example.demo.dto.response.ChatMessageDto;
import com.example.demo.model.ChatMessage;
import com.example.demo.model.Role;
import com.example.demo.model.User;
import com.example.demo.repository.ChatMessageRepository;
import com.example.demo.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

public class ChatMessageServiceTest {

    @Mock
    private ChatMessageRepository chatMessageRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ChatMessageService chatMessageService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void testSaveTurnWithRegisteredUser() {
        User user = new User("citizen@example.com", "hash", "Citizen Rao", "9876543210", Role.ROLE_RESIDENT);
        user.setId(100L);
        when(userRepository.findByEmail("citizen@example.com")).thenReturn(Optional.of(user));

        SaveChatTurnRequest req = new SaveChatTurnRequest();
        req.setSessionId("civic-u100-test");
        req.setUserEmail("citizen@example.com");
        req.setUserMessage("Pothole on 80ft road Indiranagar");
        req.setAssistantMessage("I can help you report this pothole.");
        req.setActiveAgent("ROADS_AGENT");
        req.setModel("gemini-2.0-flash-lite");
        req.setToolsCalled(List.of("extract_road_diagnostics"));
        req.setPromptTokens(80);
        req.setCompletionTokens(40);
        req.setTotalTokens(120);

        when(chatMessageRepository.saveAll(anyList())).thenAnswer(invocation -> {
            List<ChatMessage> list = invocation.getArgument(0);
            long id = 1L;
            for (ChatMessage msg : list) {
                msg.setId(id++);
                msg.setCreatedAt(LocalDateTime.now());
            }
            return list;
        });

        List<ChatMessageDto> saved = chatMessageService.saveTurn(req);

        assertEquals(2, saved.size());
        assertEquals("USER", saved.get(0).getSender());
        assertEquals("Pothole on 80ft road Indiranagar", saved.get(0).getMessageText());
        assertEquals(100L, saved.get(0).getUserId());

        assertEquals("ASSISTANT", saved.get(1).getSender());
        assertEquals("I can help you report this pothole.", saved.get(1).getMessageText());
        assertEquals(List.of("extract_road_diagnostics"), saved.get(1).getToolsCalled());
        verify(chatMessageRepository, times(1)).saveAll(anyList());
    }

    @Test
    void testSaveTurnWithGuestUser() {
        // Guest user has null userEmail
        SaveChatTurnRequest req = new SaveChatTurnRequest();
        req.setSessionId("civic-guest-555");
        req.setUserEmail(null);
        req.setUserMessage("Broken streetlight");
        req.setAssistantMessage("Checking BESCOM jurisdiction.");
        req.setActiveAgent("ELECTRICAL_AGENT");
        req.setModel("gemini-2.0-flash-lite");

        when(chatMessageRepository.saveAll(anyList())).thenAnswer(invocation -> {
            List<ChatMessage> list = invocation.getArgument(0);
            long id = 1L;
            for (ChatMessage msg : list) {
                msg.setId(id++);
                msg.setCreatedAt(LocalDateTime.now());
            }
            return list;
        });

        List<ChatMessageDto> saved = chatMessageService.saveTurn(req);

        assertEquals(2, saved.size());
        assertNull(saved.get(0).getUserId());
        assertNull(saved.get(1).getUserId());
        verify(userRepository, never()).findByEmail(anyString());
    }

    @Test
    void testGetMessagesBySessionId() {
        ChatMessage msg = new ChatMessage("session-1", null, "USER", "Hello", "ORCHESTRATOR", null, 10, "gemini");
        msg.setId(1L);
        msg.setCreatedAt(LocalDateTime.now());

        when(chatMessageRepository.findBySessionIdOrderByCreatedAtAsc("session-1"))
                .thenReturn(List.of(msg));

        List<ChatMessageDto> results = chatMessageService.getMessagesBySessionId("session-1");
        assertEquals(1, results.size());
        assertEquals("Hello", results.get(0).getMessageText());
    }
}

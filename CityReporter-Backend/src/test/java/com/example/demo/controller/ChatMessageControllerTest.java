package com.example.demo.controller;

import com.example.demo.dto.request.SaveChatMessageRequest;
import com.example.demo.dto.request.SaveChatTurnRequest;
import com.example.demo.dto.response.ApiResponse;
import com.example.demo.dto.response.ChatMessageDto;
import com.example.demo.security.UserPrincipal;
import com.example.demo.service.ChatMessageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

public class ChatMessageControllerTest {

    @Mock
    private ChatMessageService chatMessageService;

    @InjectMocks
    private ChatMessageController chatMessageController;

    private UserPrincipal testResident;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        testResident = new UserPrincipal(
                1L, "citizen@example.com", "hash", "Citizen User",
                null, List.of(new SimpleGrantedAuthority("ROLE_RESIDENT")), true);
    }

    @Test
    void testSaveChatTurnSuccessfully() {
        SaveChatTurnRequest request = new SaveChatTurnRequest();
        request.setSessionId("civic-u1-12345");
        request.setUserEmail("citizen@example.com");
        request.setUserMessage("Pothole near Koramangala 4th block");
        request.setAssistantMessage("I have drafted the pothole report for BBMP.");
        request.setActiveAgent("ROADS_AGENT");
        request.setModel("gemini-2.0-flash-lite");
        request.setToolsCalled(List.of("extract_road_diagnostics", "check_nearby_duplicates"));
        request.setPromptTokens(120);
        request.setCompletionTokens(65);
        request.setTotalTokens(185);

        ChatMessageDto userDto = new ChatMessageDto();
        userDto.setId(1L);
        userDto.setSessionId("civic-u1-12345");
        userDto.setSender("USER");
        userDto.setMessageText("Pothole near Koramangala 4th block");
        userDto.setActiveAgent("ROADS_AGENT");
        userDto.setTokensUsed(120);
        userDto.setCreatedAt(LocalDateTime.now());

        ChatMessageDto assistantDto = new ChatMessageDto();
        assistantDto.setId(2L);
        assistantDto.setSessionId("civic-u1-12345");
        assistantDto.setSender("ASSISTANT");
        assistantDto.setMessageText("I have drafted the pothole report for BBMP.");
        assistantDto.setActiveAgent("ROADS_AGENT");
        assistantDto.setToolsCalled(List.of("extract_road_diagnostics", "check_nearby_duplicates"));
        assistantDto.setTokensUsed(65);
        assistantDto.setCreatedAt(LocalDateTime.now());

        when(chatMessageService.saveTurn(any(SaveChatTurnRequest.class), eq(testResident)))
                .thenReturn(List.of(userDto, assistantDto));

        ResponseEntity<ApiResponse<List<ChatMessageDto>>> response = chatMessageController.saveChatTurn(request, testResident);

        assertNotNull(response);
        assertEquals(201, response.getStatusCode().value());
        assertTrue(response.getBody().isSuccess());
        assertEquals(2, response.getBody().getData().size());
        assertEquals("USER", response.getBody().getData().get(0).getSender());
        assertEquals("ASSISTANT", response.getBody().getData().get(1).getSender());
    }

    @Test
    void testSaveSingleMessage() {
        SaveChatMessageRequest request = new SaveChatMessageRequest();
        request.setSessionId("civic-guest-999");
        request.setSender("USER");
        request.setMessageText("Broken streetlight on 100ft road");

        ChatMessageDto dto = new ChatMessageDto();
        dto.setId(10L);
        dto.setSessionId("civic-guest-999");
        dto.setSender("USER");
        dto.setMessageText("Broken streetlight on 100ft road");

        when(chatMessageService.saveMessage(any(SaveChatMessageRequest.class), eq(testResident))).thenReturn(dto);

        ResponseEntity<ApiResponse<ChatMessageDto>> response = chatMessageController.saveMessage(request, testResident);

        assertNotNull(response);
        assertEquals(201, response.getStatusCode().value());
        assertTrue(response.getBody().isSuccess());
        assertEquals("USER", response.getBody().getData().getSender());
        assertEquals("civic-guest-999", response.getBody().getData().getSessionId());
    }

    @Test
    void testGetSessionMessages() {
        ChatMessageDto dto = new ChatMessageDto();
        dto.setId(5L);
        dto.setSessionId("civic-u1-12345");
        dto.setSender("USER");
        dto.setMessageText("Hello assistant");

        when(chatMessageService.getMessagesBySessionId("civic-u1-12345", testResident))
                .thenReturn(List.of(dto));

        ResponseEntity<ApiResponse<List<ChatMessageDto>>> response =
                chatMessageController.getSessionMessages("civic-u1-12345", testResident);

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().isSuccess());
        assertEquals(1, response.getBody().getData().size());
        assertEquals("Hello assistant", response.getBody().getData().get(0).getMessageText());
    }
}

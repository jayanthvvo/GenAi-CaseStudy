package com.example.demo.controller;

import com.example.demo.dto.request.SaveChatMessageRequest;
import com.example.demo.dto.request.SaveChatTurnRequest;
import com.example.demo.dto.response.ApiResponse;
import com.example.demo.dto.response.ChatMessageDto;
import com.example.demo.security.UserPrincipal;
import com.example.demo.service.ChatMessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/chat")
@PreAuthorize("isAuthenticated()")
@Tag(name = "AI Chat Dialogue Storage", description = "Endpoints for persisting and querying civic AI chatbot messages in MySQL")
public class ChatMessageController {

    private final ChatMessageService chatMessageService;

    public ChatMessageController(ChatMessageService chatMessageService) {
        this.chatMessageService = chatMessageService;
    }

    @PostMapping("/turn")
    @Operation(summary = "Persist complete dialogue turn (citizen message and assistant reply) to MySQL")
    public ResponseEntity<ApiResponse<List<ChatMessageDto>>> saveChatTurn(
            @Valid @RequestBody SaveChatTurnRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<ChatMessageDto> saved = chatMessageService.saveTurn(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created("Chat turn persisted successfully", saved));
    }

    @PostMapping("/messages")
    @Operation(summary = "Persist an individual chatbot message to MySQL")
    public ResponseEntity<ApiResponse<ChatMessageDto>> saveMessage(
            @Valid @RequestBody SaveChatMessageRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ChatMessageDto saved = chatMessageService.saveMessage(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created("Chat message persisted successfully", saved));
    }

    @GetMapping("/messages")
    @Operation(summary = "Retrieve all chat messages for a specific session ordered chronologically")
    public ResponseEntity<ApiResponse<List<ChatMessageDto>>> getSessionMessages(
            @RequestParam(name = "sessionId") String sessionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<ChatMessageDto> messages = chatMessageService.getMessagesBySessionId(sessionId, principal);
        return ResponseEntity.ok(ApiResponse.ok("Retrieved " + messages.size() + " messages for session", messages));
    }

    @GetMapping("/user")
    @Operation(summary = "Retrieve all chat messages for a user ordered by creation time")
    public ResponseEntity<ApiResponse<List<ChatMessageDto>>> getUserMessages(
            @RequestParam(name = "email") String email,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<ChatMessageDto> messages = chatMessageService.getMessagesByUserEmail(email, principal);
        return ResponseEntity.ok(ApiResponse.ok("Retrieved " + messages.size() + " messages for user", messages));
    }

    @DeleteMapping("/session/{sessionId}")
    @Operation(summary = "Permanently delete all chat messages for a specific session from MySQL")
    public ResponseEntity<ApiResponse<Long>> deleteSessionMessages(
            @PathVariable(name = "sessionId") String sessionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        long deleted = chatMessageService.deleteSessionMessages(sessionId, principal);
        return ResponseEntity.ok(ApiResponse.ok("Deleted " + deleted + " chat messages for session", deleted));
    }
}

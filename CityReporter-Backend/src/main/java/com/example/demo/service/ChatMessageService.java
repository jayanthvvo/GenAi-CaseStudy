package com.example.demo.service;

import com.example.demo.dto.request.SaveChatMessageRequest;
import com.example.demo.dto.request.SaveChatTurnRequest;
import com.example.demo.dto.response.ChatMessageDto;
import com.example.demo.exception.ForbiddenException;
import com.example.demo.exception.UnauthorizedException;
import com.example.demo.model.ChatMessage;
import com.example.demo.model.User;
import com.example.demo.repository.ChatMessageRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.security.UserPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class ChatMessageService {

    private static final Logger log = LoggerFactory.getLogger(ChatMessageService.class);

    private final ChatMessageRepository chatMessageRepository;
    private final UserRepository userRepository;

    public ChatMessageService(ChatMessageRepository chatMessageRepository, UserRepository userRepository) {
        this.chatMessageRepository = chatMessageRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public ChatMessageDto saveMessage(SaveChatMessageRequest request, UserPrincipal principal) {
        UserPrincipal actor = requirePrincipal(principal);
        assertSessionWriteAllowed(request.getSessionId(), actor);
        String effectiveEmail = isAdmin(actor) && request.getUserEmail() != null && !request.getUserEmail().isBlank()
                ? request.getUserEmail()
                : actor.getUsername();
        request.setUserEmail(effectiveEmail);
        return saveMessage(request);
    }

    @Transactional
    public ChatMessageDto saveMessage(SaveChatMessageRequest request) {
        User user = resolveUser(request.getUserEmail());

        String toolsStr = (request.getToolsCalled() != null && !request.getToolsCalled().isEmpty())
                ? String.join(", ", request.getToolsCalled())
                : null;

        ChatMessage message = new ChatMessage(
                request.getSessionId(),
                user,
                request.getSender() != null ? request.getSender().toUpperCase() : "USER",
                request.getMessageText(),
                request.getActiveAgent(),
                toolsStr,
                request.getTokensUsed(),
                request.getModel()
        );

        ChatMessage saved = chatMessageRepository.save(message);
        log.info("Persisted chat message [id={}, session={}, sender={}] to MySQL",
                saved.getId(), saved.getSessionId(), saved.getSender());
        return ChatMessageDto.fromEntity(saved);
    }

    @Transactional
    public List<ChatMessageDto> saveTurn(SaveChatTurnRequest request, UserPrincipal principal) {
        UserPrincipal actor = requirePrincipal(principal);
        assertSessionWriteAllowed(request.getSessionId(), actor);
        String effectiveEmail = isAdmin(actor) && request.getUserEmail() != null && !request.getUserEmail().isBlank()
                ? request.getUserEmail()
                : actor.getUsername();
        request.setUserEmail(effectiveEmail);
        return saveTurn(request);
    }

    @Transactional
    public List<ChatMessageDto> saveTurn(SaveChatTurnRequest request) {
        User user = resolveUser(request.getUserEmail());
        List<ChatMessage> toSave = new ArrayList<>();

        // 1. Citizen message
        ChatMessage userMsg = new ChatMessage(
                request.getSessionId(),
                user,
                "USER",
                request.getUserMessage(),
                request.getActiveAgent(),
                null,
                request.getPromptTokens(),
                request.getModel()
        );
        toSave.add(userMsg);

        // 2. Assistant message
        String toolsStr = (request.getToolsCalled() != null && !request.getToolsCalled().isEmpty())
                ? String.join(", ", request.getToolsCalled())
                : null;

        ChatMessage assistantMsg = new ChatMessage(
                request.getSessionId(),
                user,
                "ASSISTANT",
                request.getAssistantMessage(),
                request.getActiveAgent(),
                toolsStr,
                request.getCompletionTokens(),
                request.getModel()
        );
        toSave.add(assistantMsg);

        List<ChatMessage> savedList = chatMessageRepository.saveAll(toSave);
        log.info("Persisted complete dialogue turn [session={}, messagesCount={}] to MySQL",
                request.getSessionId(), savedList.size());

        return savedList.stream().map(ChatMessageDto::fromEntity).toList();
    }

    @Transactional(readOnly = true)
    public List<ChatMessageDto> getMessagesBySessionId(String sessionId, UserPrincipal principal) {
        UserPrincipal actor = requirePrincipal(principal);
        assertSessionOwnership(sessionId, actor);
        return getMessagesBySessionId(sessionId);
    }

    @Transactional(readOnly = true)
    public List<ChatMessageDto> getMessagesBySessionId(String sessionId) {
        return chatMessageRepository.findBySessionIdOrderByCreatedAtAsc(sessionId)
                .stream()
                .map(ChatMessageDto::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ChatMessageDto> getMessagesByUserEmail(String userEmail, UserPrincipal principal) {
        UserPrincipal actor = requirePrincipal(principal);
        if (!isAdmin(actor) && (userEmail == null || !userEmail.trim().equalsIgnoreCase(actor.getUsername()))) {
            throw new ForbiddenException("You are not authorized to access another user's chat history");
        }
        return getMessagesByUserEmail(userEmail);
    }

    @Transactional(readOnly = true)
    public List<ChatMessageDto> getMessagesByUserEmail(String userEmail) {
        Optional<User> userOpt = userRepository.findByEmail(userEmail);
        if (userOpt.isEmpty()) {
            return List.of();
        }
        return chatMessageRepository.findByUserOrderByCreatedAtDesc(userOpt.get())
                .stream()
                .map(ChatMessageDto::fromEntity)
                .toList();
    }

    @Transactional
    public long deleteSessionMessages(String sessionId, UserPrincipal principal) {
        UserPrincipal actor = requirePrincipal(principal);
        assertSessionOwnership(sessionId, actor);
        return deleteSessionMessages(sessionId);
    }

    @Transactional
    public long deleteSessionMessages(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return 0;
        }
        long deleted = chatMessageRepository.deleteBySessionId(sessionId);
        log.info("Deleted {} chat messages for session [{}] from MySQL database", deleted, sessionId);
        return deleted;
    }

    private User resolveUser(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        return userRepository.findByEmail(email).orElse(null);
    }

    private UserPrincipal requirePrincipal(UserPrincipal principal) {
        if (principal == null) {
            throw new UnauthorizedException("Authentication required to access chat history");
        }
        return principal;
    }

    private boolean isAdmin(UserPrincipal principal) {
        return principal.getAuthorities() != null
                && principal.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    private void assertSessionWriteAllowed(String sessionId, UserPrincipal principal) {
        assertSessionOwnership(sessionId, principal);
    }

    private void assertSessionOwnership(String sessionId, UserPrincipal principal) {
        if (isAdmin(principal) || sessionId == null || sessionId.isBlank()) {
            return;
        }
        Long prefixedUserId = extractUserIdFromSessionPrefix(sessionId);
        if (prefixedUserId != null && !prefixedUserId.equals(principal.getId())) {
            throw new ForbiddenException("Session does not belong to the authenticated user");
        }
        List<ChatMessage> existing = chatMessageRepository.findBySessionIdOrderByCreatedAtAsc(sessionId);
        boolean ownedByOtherUser = existing.stream()
                .anyMatch(m -> m.getUser() != null && !m.getUser().getId().equals(principal.getId()));
        if (ownedByOtherUser) {
            throw new ForbiddenException("Session belongs to another user");
        }
    }

    private Long extractUserIdFromSessionPrefix(String sessionId) {
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("^(?:civic|staff|admin)-u(\\d+)-", java.util.regex.Pattern.CASE_INSENSITIVE)
                .matcher(sessionId.trim());
        if (m.find()) {
            try {
                return Long.parseLong(m.group(1));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}

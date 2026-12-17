package com.example.demo.service;

import com.example.demo.dto.request.CommentRequest;
import com.example.demo.dto.response.CommentDto;
import com.example.demo.exception.ForbiddenException;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.model.*;
import com.example.demo.repository.IssueCommentRepository;
import com.example.demo.repository.IssueRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CommentService {

    private final IssueCommentRepository commentRepository;
    private final IssueRepository issueRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public CommentService(
            IssueCommentRepository commentRepository,
            IssueRepository issueRepository,
            UserRepository userRepository,
            NotificationService notificationService) {
        this.commentRepository = commentRepository;
        this.issueRepository = issueRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public CommentDto addComment(Long issueId, CommentRequest request, UserPrincipal principal) {
        Issue issue = issueRepository.findById(issueId)
                .orElseThrow(() -> new ResourceNotFoundException("Issue not found with id: " + issueId));

        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + principal.getId()));

        boolean isStaffOrAdmin = user.getRole() == Role.ROLE_STAFF || user.getRole() == Role.ROLE_ADMIN;
        boolean isInternal = Boolean.TRUE.equals(request.getIsInternalNote());

        if (user.getRole() == Role.ROLE_STAFF) {
            if (user.getDepartment() == null || issue.getDepartment() == null
                    || !issue.getDepartment().getId().equals(user.getDepartment().getId())) {
                throw new ForbiddenException("Staff members can only comment on issues in their assigned department");
            }
        }

        if (isInternal && !isStaffOrAdmin) {
            throw new ForbiddenException("Only staff and administrators can post internal notes");
        }

        IssueComment comment = new IssueComment(issue, user, request.getCommentText().trim(), isInternal);
        IssueComment savedComment = commentRepository.save(comment);

        // Notify other parties if it's a public comment
        if (!isInternal) {
            if (!issue.getResident().getId().equals(user.getId())) {
                notificationService.sendNotification(
                        issue.getResident(),
                        issue,
                        "New Comment on Issue #" + issue.getTrackingNumber(),
                        user.getFullName() + ": " + truncate(request.getCommentText(), 80),
                        NotificationType.COMMENT
                );
            } else if (issue.getAssignedStaff() != null) {
                notificationService.sendNotification(
                        issue.getAssignedStaff(),
                        issue,
                        "Citizen Comment on #" + issue.getTrackingNumber(),
                        user.getFullName() + ": " + truncate(request.getCommentText(), 80),
                        NotificationType.COMMENT
                );
            }
        }

        return CommentDto.from(savedComment);
    }

    private String truncate(String text, int maxLength) {
        if (text == null) return "";
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...";
    }
}

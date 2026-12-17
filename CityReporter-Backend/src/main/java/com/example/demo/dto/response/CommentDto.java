package com.example.demo.dto.response;

import com.example.demo.model.IssueComment;
import java.time.LocalDateTime;

public class CommentDto {

    private Long id;
    private Long userId;
    private String userFullName;
    private String userRole;
    private String commentText;
    private Boolean isInternalNote;
    private LocalDateTime createdAt;

    public CommentDto() {}

    public static CommentDto from(IssueComment comment) {
        if (comment == null) return null;
        CommentDto dto = new CommentDto();
        dto.setId(comment.getId());
        if (comment.getUser() != null) {
            dto.setUserId(comment.getUser().getId());
            dto.setUserFullName(comment.getUser().getFullName());
            dto.setUserRole(comment.getUser().getRole().name());
        }
        dto.setCommentText(comment.getCommentText());
        dto.setIsInternalNote(comment.getIsInternalNote());
        dto.setCreatedAt(comment.getCreatedAt());
        return dto;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getUserFullName() { return userFullName; }
    public void setUserFullName(String userFullName) { this.userFullName = userFullName; }

    public String getUserRole() { return userRole; }
    public void setUserRole(String userRole) { this.userRole = userRole; }

    public String getCommentText() { return commentText; }
    public void setCommentText(String commentText) { this.commentText = commentText; }

    public Boolean getIsInternalNote() { return isInternalNote; }
    public void setIsInternalNote(Boolean internalNote) { isInternalNote = internalNote; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}

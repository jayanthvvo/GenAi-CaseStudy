package com.example.demo.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CommentRequest {

    @NotBlank(message = "Comment text is required")
    @Size(max = 1000, message = "Comment must not exceed 1000 characters")
    private String commentText;

    private Boolean isInternalNote = false;

    public CommentRequest() {}

    public CommentRequest(String commentText, Boolean isInternalNote) {
        this.commentText = commentText;
        this.isInternalNote = isInternalNote != null ? isInternalNote : false;
    }

    public String getCommentText() { return commentText; }
    public void setCommentText(String commentText) { this.commentText = commentText; }

    public Boolean getIsInternalNote() { return isInternalNote; }
    public void setIsInternalNote(Boolean internalNote) { isInternalNote = internalNote; }
}

package com.example.demo.dto.response;

import com.example.demo.model.AttachmentType;
import com.example.demo.model.IssueAttachment;
import java.time.LocalDateTime;

public class AttachmentDto {

    private Long id;
    private String fileUrl;
    private String fileKey;
    private String fileType;
    private Long fileSizeBytes;
    private AttachmentType attachmentType;
    private Long uploadedByUserId;
    private String uploadedByName;
    private LocalDateTime createdAt;

    public AttachmentDto() {}

    public static AttachmentDto from(IssueAttachment attachment) {
        if (attachment == null) return null;
        AttachmentDto dto = new AttachmentDto();
        dto.setId(attachment.getId());
        dto.setFileUrl(attachment.getFileUrl());
        dto.setFileKey(attachment.getFileKey());
        dto.setFileType(attachment.getFileType());
        dto.setFileSizeBytes(attachment.getFileSizeBytes());
        dto.setAttachmentType(attachment.getAttachmentType());
        if (attachment.getUploadedByUser() != null) {
            dto.setUploadedByUserId(attachment.getUploadedByUser().getId());
            dto.setUploadedByName(attachment.getUploadedByUser().getFullName());
        }
        dto.setCreatedAt(attachment.getCreatedAt());
        return dto;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getFileUrl() { return fileUrl; }
    public void setFileUrl(String fileUrl) { this.fileUrl = fileUrl; }

    public String getFileKey() { return fileKey; }
    public void setFileKey(String fileKey) { this.fileKey = fileKey; }

    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }

    public Long getFileSizeBytes() { return fileSizeBytes; }
    public void setFileSizeBytes(Long fileSizeBytes) { this.fileSizeBytes = fileSizeBytes; }

    public AttachmentType getAttachmentType() { return attachmentType; }
    public void setAttachmentType(AttachmentType attachmentType) { this.attachmentType = attachmentType; }

    public Long getUploadedByUserId() { return uploadedByUserId; }
    public void setUploadedByUserId(Long uploadedByUserId) { this.uploadedByUserId = uploadedByUserId; }

    public String getUploadedByName() { return uploadedByName; }
    public void setUploadedByName(String uploadedByName) { this.uploadedByName = uploadedByName; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}

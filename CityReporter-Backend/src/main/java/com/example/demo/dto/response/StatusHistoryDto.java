package com.example.demo.dto.response;

import com.example.demo.model.IssueStatus;
import com.example.demo.model.IssueStatusHistory;
import java.time.LocalDateTime;

public class StatusHistoryDto {

    private Long id;
    private IssueStatus fromStatus;
    private IssueStatus toStatus;
    private Long changedByUserId;
    private String changedByName;
    private String reasonNote;
    private LocalDateTime timestamp;

    public StatusHistoryDto() {}

    public static StatusHistoryDto from(IssueStatusHistory history) {
        if (history == null) return null;
        StatusHistoryDto dto = new StatusHistoryDto();
        dto.setId(history.getId());
        dto.setFromStatus(history.getFromStatus());
        dto.setToStatus(history.getToStatus());
        if (history.getChangedByUser() != null) {
            dto.setChangedByUserId(history.getChangedByUser().getId());
            dto.setChangedByName(history.getChangedByUser().getFullName());
        }
        dto.setReasonNote(history.getReasonNote());
        dto.setTimestamp(history.getCreatedAt());
        return dto;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public IssueStatus getFromStatus() { return fromStatus; }
    public void setFromStatus(IssueStatus fromStatus) { this.fromStatus = fromStatus; }

    public IssueStatus getToStatus() { return toStatus; }
    public void setToStatus(IssueStatus toStatus) { this.toStatus = toStatus; }

    public Long getChangedByUserId() { return changedByUserId; }
    public void setChangedByUserId(Long changedByUserId) { this.changedByUserId = changedByUserId; }

    public String getChangedByName() { return changedByName; }
    public void setChangedByName(String changedByName) { this.changedByName = changedByName; }

    public String getReasonNote() { return reasonNote; }
    public void setReasonNote(String reasonNote) { this.reasonNote = reasonNote; }

    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }
}

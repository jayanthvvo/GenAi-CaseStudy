package com.example.demo.dto.request;

import com.example.demo.model.IssueStatus;
import jakarta.validation.constraints.NotNull;

public class UpdateIssueStatusRequest {

    @NotNull(message = "Target status is required")
    private IssueStatus targetStatus;

    private String reasonNote;

    private String resolutionNotes;

    private String beforeImageKey;

    private String afterImageKey;

    public UpdateIssueStatusRequest() {}

    public IssueStatus getTargetStatus() { return targetStatus; }
    public void setTargetStatus(IssueStatus targetStatus) { this.targetStatus = targetStatus; }

    public String getReasonNote() { return reasonNote; }
    public void setReasonNote(String reasonNote) { this.reasonNote = reasonNote; }

    public String getResolutionNotes() { return resolutionNotes; }
    public void setResolutionNotes(String resolutionNotes) { this.resolutionNotes = resolutionNotes; }

    public String getBeforeImageKey() { return beforeImageKey; }
    public void setBeforeImageKey(String beforeImageKey) { this.beforeImageKey = beforeImageKey; }

    public String getAfterImageKey() { return afterImageKey; }
    public void setAfterImageKey(String afterImageKey) { this.afterImageKey = afterImageKey; }
}

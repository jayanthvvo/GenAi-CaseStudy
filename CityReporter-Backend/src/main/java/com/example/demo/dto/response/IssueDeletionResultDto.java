package com.example.demo.dto.response;

import com.example.demo.model.IssueStatus;

public class IssueDeletionResultDto {

    private Long issueId;
    private String trackingNumber;
    private String title;
    private IssueStatus previousStatus;
    private boolean wasInWork;
    private boolean residentNotified;
    private String residentName;
    private boolean staffNotified;
    private String assignedStaffName;
    private int deletedAttachmentsCount;
    private int deletedImageFilesCount;

    public IssueDeletionResultDto() {}

    public Long getIssueId() { return issueId; }
    public void setIssueId(Long issueId) { this.issueId = issueId; }

    public String getTrackingNumber() { return trackingNumber; }
    public void setTrackingNumber(String trackingNumber) { this.trackingNumber = trackingNumber; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public IssueStatus getPreviousStatus() { return previousStatus; }
    public void setPreviousStatus(IssueStatus previousStatus) { this.previousStatus = previousStatus; }

    public boolean isWasInWork() { return wasInWork; }
    public void setWasInWork(boolean wasInWork) { this.wasInWork = wasInWork; }

    public boolean isResidentNotified() { return residentNotified; }
    public void setResidentNotified(boolean residentNotified) { this.residentNotified = residentNotified; }

    public String getResidentName() { return residentName; }
    public void setResidentName(String residentName) { this.residentName = residentName; }

    public boolean isStaffNotified() { return staffNotified; }
    public void setStaffNotified(boolean staffNotified) { this.staffNotified = staffNotified; }

    public String getAssignedStaffName() { return assignedStaffName; }
    public void setAssignedStaffName(String assignedStaffName) { this.assignedStaffName = assignedStaffName; }

    public int getDeletedAttachmentsCount() { return deletedAttachmentsCount; }
    public void setDeletedAttachmentsCount(int deletedAttachmentsCount) { this.deletedAttachmentsCount = deletedAttachmentsCount; }

    public int getDeletedImageFilesCount() { return deletedImageFilesCount; }
    public void setDeletedImageFilesCount(int deletedImageFilesCount) { this.deletedImageFilesCount = deletedImageFilesCount; }
}

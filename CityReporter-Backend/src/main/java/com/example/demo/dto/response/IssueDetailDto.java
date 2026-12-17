package com.example.demo.dto.response;

import com.example.demo.model.IssueStatus;
import com.example.demo.model.Priority;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class IssueDetailDto {

    private Long id;
    private String trackingNumber;
    private String title;
    private String description;
    private Long categoryId;
    private String categoryName;
    private Long departmentId;
    private String departmentName;
    private String departmentContactEmail;
    private Priority priority;
    private IssueStatus status;

    private Long residentId;
    private String residentName;
    private String residentEmail;

    private Long assignedStaffId;
    private String assignedStaffName;
    private String assignedStaffEmail;

    private String addressText;
    private Double latitude;
    private Double longitude;

    private Integer upvoteCount;
    private Boolean hasUserUpvoted = false;

    private LocalDateTime slaDeadline;
    private Boolean isOverdue = false;
    private Double remainingSlaHours;
    private Boolean resolvedWithinSla;

    private String resolutionNotes;
    private LocalDateTime resolvedAt;
    private LocalDateTime closedAt;
    private Integer reopenCount;

    private List<AttachmentDto> initialEvidence = new ArrayList<>();
    private AttachmentDto beforeImage;
    private AttachmentDto afterImage;
    private List<AttachmentDto> reopenEvidence = new ArrayList<>();

    private List<StatusHistoryDto> statusTimeline = new ArrayList<>();
    private List<CommentDto> comments = new ArrayList<>();

    private Boolean canConfirmOrReopen = false;
    private Boolean canUpdateStatus = false;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public IssueDetailDto() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTrackingNumber() { return trackingNumber; }
    public void setTrackingNumber(String trackingNumber) { this.trackingNumber = trackingNumber; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }

    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }

    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }

    public String getDepartmentContactEmail() { return departmentContactEmail; }
    public void setDepartmentContactEmail(String departmentContactEmail) { this.departmentContactEmail = departmentContactEmail; }

    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority; }

    public IssueStatus getStatus() { return status; }
    public void setStatus(IssueStatus status) { this.status = status; }

    public Long getResidentId() { return residentId; }
    public void setResidentId(Long residentId) { this.residentId = residentId; }

    public String getResidentName() { return residentName; }
    public void setResidentName(String residentName) { this.residentName = residentName; }

    public String getResidentEmail() { return residentEmail; }
    public void setResidentEmail(String residentEmail) { this.residentEmail = residentEmail; }

    public Long getAssignedStaffId() { return assignedStaffId; }
    public void setAssignedStaffId(Long assignedStaffId) { this.assignedStaffId = assignedStaffId; }

    public String getAssignedStaffName() { return assignedStaffName; }
    public void setAssignedStaffName(String assignedStaffName) { this.assignedStaffName = assignedStaffName; }

    public String getAssignedStaffEmail() { return assignedStaffEmail; }
    public void setAssignedStaffEmail(String assignedStaffEmail) { this.assignedStaffEmail = assignedStaffEmail; }

    public String getAddressText() { return addressText; }
    public void setAddressText(String addressText) { this.addressText = addressText; }

    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }

    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }

    public Integer getUpvoteCount() { return upvoteCount; }
    public void setUpvoteCount(Integer upvoteCount) { this.upvoteCount = upvoteCount; }

    public Boolean getHasUserUpvoted() { return hasUserUpvoted; }
    public void setHasUserUpvoted(Boolean hasUserUpvoted) { this.hasUserUpvoted = hasUserUpvoted; }

    public LocalDateTime getSlaDeadline() { return slaDeadline; }
    public void setSlaDeadline(LocalDateTime slaDeadline) { this.slaDeadline = slaDeadline; }

    public Boolean getIsOverdue() { return isOverdue; }
    public void setIsOverdue(Boolean overdue) { isOverdue = overdue; }

    public Double getRemainingSlaHours() { return remainingSlaHours; }
    public void setRemainingSlaHours(Double remainingSlaHours) { this.remainingSlaHours = remainingSlaHours; }

    public Boolean getResolvedWithinSla() { return resolvedWithinSla; }
    public void setResolvedWithinSla(Boolean resolvedWithinSla) { this.resolvedWithinSla = resolvedWithinSla; }

    public String getResolutionNotes() { return resolutionNotes; }
    public void setResolutionNotes(String resolutionNotes) { this.resolutionNotes = resolutionNotes; }

    public LocalDateTime getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(LocalDateTime resolvedAt) { this.resolvedAt = resolvedAt; }

    public LocalDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(LocalDateTime closedAt) { this.closedAt = closedAt; }

    public Integer getReopenCount() { return reopenCount; }
    public void setReopenCount(Integer reopenCount) { this.reopenCount = reopenCount; }

    public List<AttachmentDto> getInitialEvidence() { return initialEvidence; }
    public void setInitialEvidence(List<AttachmentDto> initialEvidence) { this.initialEvidence = initialEvidence; }

    public AttachmentDto getBeforeImage() { return beforeImage; }
    public void setBeforeImage(AttachmentDto beforeImage) { this.beforeImage = beforeImage; }

    public AttachmentDto getAfterImage() { return afterImage; }
    public void setAfterImage(AttachmentDto afterImage) { this.afterImage = afterImage; }

    public List<AttachmentDto> getReopenEvidence() { return reopenEvidence; }
    public void setReopenEvidence(List<AttachmentDto> reopenEvidence) { this.reopenEvidence = reopenEvidence; }

    public List<StatusHistoryDto> getStatusTimeline() { return statusTimeline; }
    public void setStatusTimeline(List<StatusHistoryDto> statusTimeline) { this.statusTimeline = statusTimeline; }

    public List<CommentDto> getComments() { return comments; }
    public void setComments(List<CommentDto> comments) { this.comments = comments; }

    public Boolean getCanConfirmOrReopen() { return canConfirmOrReopen; }
    public void setCanConfirmOrReopen(Boolean canConfirmOrReopen) { this.canConfirmOrReopen = canConfirmOrReopen; }

    public Boolean getCanUpdateStatus() { return canUpdateStatus; }
    public void setCanUpdateStatus(Boolean canUpdateStatus) { this.canUpdateStatus = canUpdateStatus; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}

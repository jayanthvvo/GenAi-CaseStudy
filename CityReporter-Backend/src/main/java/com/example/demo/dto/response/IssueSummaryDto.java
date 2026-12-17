package com.example.demo.dto.response;

import com.example.demo.model.Issue;
import com.example.demo.model.IssueStatus;
import com.example.demo.model.Priority;
import java.time.LocalDateTime;

public class IssueSummaryDto {

    private Long id;
    private String trackingNumber;
    private String title;
    private Long categoryId;
    private String categoryName;
    private Long departmentId;
    private String departmentName;
    private Priority priority;
    private IssueStatus status;
    private String addressText;
    private Double latitude;
    private Double longitude;
    private Integer upvoteCount;
    private Boolean isOverdue;
    private LocalDateTime slaDeadline;
    private String thumbnailUrl;
    private Long assignedStaffId;
    private String assignedStaffName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public IssueSummaryDto() {}

    public static IssueSummaryDto from(Issue issue, String thumbnailUrl) {
        IssueSummaryDto dto = new IssueSummaryDto();
        dto.setId(issue.getId());
        dto.setTrackingNumber(issue.getTrackingNumber());
        dto.setTitle(issue.getTitle());
        if (issue.getCategory() != null) {
            dto.setCategoryId(issue.getCategory().getId());
            dto.setCategoryName(issue.getCategory().getName());
        }
        if (issue.getDepartment() != null) {
            dto.setDepartmentId(issue.getDepartment().getId());
            dto.setDepartmentName(issue.getDepartment().getName());
        }
        dto.setPriority(issue.getPriority());
        dto.setStatus(issue.getStatus());
        dto.setAddressText(issue.getAddressText());
        dto.setLatitude(issue.getLatitude());
        dto.setLongitude(issue.getLongitude());
        dto.setUpvoteCount(issue.getUpvoteCount());
        dto.setIsOverdue(issue.getIsOverdue());
        dto.setSlaDeadline(issue.getSlaDeadline());
        dto.setThumbnailUrl(thumbnailUrl);
        if (issue.getAssignedStaff() != null) {
            dto.setAssignedStaffId(issue.getAssignedStaff().getId());
            dto.setAssignedStaffName(issue.getAssignedStaff().getFullName());
        }
        dto.setCreatedAt(issue.getCreatedAt());
        dto.setUpdatedAt(issue.getUpdatedAt());
        return dto;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTrackingNumber() { return trackingNumber; }
    public void setTrackingNumber(String trackingNumber) { this.trackingNumber = trackingNumber; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }

    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }

    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }

    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority; }

    public IssueStatus getStatus() { return status; }
    public void setStatus(IssueStatus status) { this.status = status; }

    public String getAddressText() { return addressText; }
    public void setAddressText(String addressText) { this.addressText = addressText; }

    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }

    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }

    public Integer getUpvoteCount() { return upvoteCount; }
    public void setUpvoteCount(Integer upvoteCount) { this.upvoteCount = upvoteCount; }

    public Boolean getIsOverdue() { return isOverdue; }
    public void setIsOverdue(Boolean overdue) { isOverdue = overdue; }

    public LocalDateTime getSlaDeadline() { return slaDeadline; }
    public void setSlaDeadline(LocalDateTime slaDeadline) { this.slaDeadline = slaDeadline; }

    public String getThumbnailUrl() { return thumbnailUrl; }
    public void setThumbnailUrl(String thumbnailUrl) { this.thumbnailUrl = thumbnailUrl; }

    public Long getAssignedStaffId() { return assignedStaffId; }
    public void setAssignedStaffId(Long assignedStaffId) { this.assignedStaffId = assignedStaffId; }

    public String getAssignedStaffName() { return assignedStaffName; }
    public void setAssignedStaffName(String assignedStaffName) { this.assignedStaffName = assignedStaffName; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}

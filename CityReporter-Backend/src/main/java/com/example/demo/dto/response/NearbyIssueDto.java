package com.example.demo.dto.response;

import com.example.demo.model.Issue;
import com.example.demo.model.IssueStatus;
import java.time.LocalDateTime;

public class NearbyIssueDto {

    private Long id;
    private String trackingNumber;
    private String title;
    private IssueStatus status;
    private String categoryName;
    private Double distanceMeters;
    private String addressText;
    private Integer upvoteCount;
    private String thumbnailUrl;
    private LocalDateTime createdAt;

    public NearbyIssueDto() {}

    public static NearbyIssueDto from(Issue issue, Double distanceMeters, String thumbnailUrl) {
        NearbyIssueDto dto = new NearbyIssueDto();
        dto.setId(issue.getId());
        dto.setTrackingNumber(issue.getTrackingNumber());
        dto.setTitle(issue.getTitle());
        dto.setStatus(issue.getStatus());
        if (issue.getCategory() != null) {
            dto.setCategoryName(issue.getCategory().getName());
        }
        dto.setDistanceMeters(distanceMeters != null ? Math.round(distanceMeters * 10.0) / 10.0 : 0.0);
        dto.setAddressText(issue.getAddressText());
        dto.setUpvoteCount(issue.getUpvoteCount());
        dto.setThumbnailUrl(thumbnailUrl);
        dto.setCreatedAt(issue.getCreatedAt());
        return dto;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTrackingNumber() { return trackingNumber; }
    public void setTrackingNumber(String trackingNumber) { this.trackingNumber = trackingNumber; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public IssueStatus getStatus() { return status; }
    public void setStatus(IssueStatus status) { this.status = status; }

    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

    public Double getDistanceMeters() { return distanceMeters; }
    public void setDistanceMeters(Double distanceMeters) { this.distanceMeters = distanceMeters; }

    public String getAddressText() { return addressText; }
    public void setAddressText(String addressText) { this.addressText = addressText; }

    public Integer getUpvoteCount() { return upvoteCount; }
    public void setUpvoteCount(Integer upvoteCount) { this.upvoteCount = upvoteCount; }

    public String getThumbnailUrl() { return thumbnailUrl; }
    public void setThumbnailUrl(String thumbnailUrl) { this.thumbnailUrl = thumbnailUrl; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}

package com.example.demo.dto.request;

import jakarta.validation.constraints.NotNull;

public class DuplicateCheckRequest {

    @NotNull(message = "Latitude is required")
    private Double latitude;

    @NotNull(message = "Longitude is required")
    private Double longitude;

    @NotNull(message = "Category ID is required")
    private Long categoryId;

    private Double radiusMeters = 100.0;

    public DuplicateCheckRequest() {}

    public DuplicateCheckRequest(Double latitude, Double longitude, Long categoryId, Double radiusMeters) {
        this.latitude = latitude;
        this.longitude = longitude;
        this.categoryId = categoryId;
        this.radiusMeters = radiusMeters != null ? radiusMeters : 100.0;
    }

    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }

    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }

    public Double getRadiusMeters() { return radiusMeters; }
    public void setRadiusMeters(Double radiusMeters) { this.radiusMeters = radiusMeters; }
}

package com.cityreporter.ai.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.io.Serializable;
import java.util.*;

public class IssueDraftDto implements Serializable {

    private static final long serialVersionUID = 1L;

    @JsonProperty("category_id")
    @JsonAlias("categoryId")
    private Integer categoryId;

    @JsonProperty("category_code")
    @JsonAlias("categoryCode")
    private String categoryCode;

    @JsonProperty("category_name")
    @JsonAlias("categoryName")
    private String categoryName;

    @JsonProperty("department_code")
    @JsonAlias("departmentCode")
    private String departmentCode;

    private String title;
    private String description;

    @JsonProperty("address_text")
    @JsonAlias("addressText")
    private String addressText;

    private Double latitude;
    private Double longitude;
    private String priority = "MEDIUM";

    @JsonProperty("attachment_keys")
    @JsonAlias("attachmentKeys")
    private List<String> attachmentKeys = new ArrayList<>();

    @JsonProperty("domain_diagnostics")
    @JsonAlias("domainDiagnostics")
    private Map<String, Object> domainDiagnostics = new LinkedHashMap<>();

    public IssueDraftDto() {}

    // Getters and Setters
    public Integer getCategoryId() { return categoryId; }
    public void setCategoryId(Integer categoryId) { this.categoryId = categoryId; }

    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }

    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

    public String getDepartmentCode() { return departmentCode; }
    public void setDepartmentCode(String departmentCode) { this.departmentCode = departmentCode; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getAddressText() { return addressText; }
    public void setAddressText(String addressText) { this.addressText = addressText; }

    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }

    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }

    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }

    public List<String> getAttachmentKeys() { return attachmentKeys; }
    public void setAttachmentKeys(List<String> attachmentKeys) { this.attachmentKeys = attachmentKeys; }

    public Map<String, Object> getDomainDiagnostics() { return domainDiagnostics; }
    public void setDomainDiagnostics(Map<String, Object> domainDiagnostics) { this.domainDiagnostics = domainDiagnostics; }
}

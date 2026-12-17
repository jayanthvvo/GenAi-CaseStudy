package com.example.demo.dto.request;

import jakarta.validation.constraints.NotNull;

public class AssignStaffRequest {

    @NotNull(message = "Department ID is required")
    private Long departmentId;

    private Long assignedStaffId;

    private String notes;

    public AssignStaffRequest() {}

    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }

    public Long getAssignedStaffId() { return assignedStaffId; }
    public void setAssignedStaffId(Long assignedStaffId) { this.assignedStaffId = assignedStaffId; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}

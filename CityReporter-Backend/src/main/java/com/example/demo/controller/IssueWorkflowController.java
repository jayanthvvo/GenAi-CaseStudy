package com.example.demo.controller;

import com.example.demo.dto.request.AssignStaffRequest;
import com.example.demo.dto.request.UpdateIssueStatusRequest;
import com.example.demo.dto.request.VerifyResolutionRequest;
import com.example.demo.dto.response.ApiResponse;
import com.example.demo.dto.response.IssueDetailDto;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.model.Issue;
import com.example.demo.model.IssueStatus;
import com.example.demo.model.User;
import com.example.demo.repository.IssueRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.security.UserPrincipal;
import com.example.demo.service.IssueService;
import com.example.demo.service.IssueStateMachineService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/issues/{id}")
@Tag(name = "Issue Workflow", description = "Endpoints for status transitions, staff assignments, and resolution verification")
public class IssueWorkflowController {

    private final IssueRepository issueRepository;
    private final UserRepository userRepository;
    private final IssueStateMachineService stateMachineService;
    private final IssueService issueService;

    public IssueWorkflowController(
            IssueRepository issueRepository,
            UserRepository userRepository,
            IssueStateMachineService stateMachineService,
            IssueService issueService) {
        this.issueRepository = issueRepository;
        this.userRepository = userRepository;
        this.stateMachineService = stateMachineService;
        this.issueService = issueService;
    }

    @PatchMapping("/status")
    @PreAuthorize("hasAnyAuthority('ROLE_STAFF', 'ROLE_ADMIN')")
    @Operation(summary = "Update issue lifecycle status (e.g. IN_PROGRESS, ON_HOLD, RESOLVED with before/after proofs)")
    public ResponseEntity<ApiResponse<IssueDetailDto>> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateIssueStatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {

        Issue issue = issueRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Issue not found with id: " + id));

        User currentUser = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        stateMachineService.transitionStatus(
                issue,
                request.getTargetStatus(),
                currentUser,
                request.getReasonNote(),
                request.getResolutionNotes(),
                request.getBeforeImageKey(),
                request.getAfterImageKey()
        );

        IssueDetailDto updated = issueService.getIssueDetail(id, principal);
        return ResponseEntity.ok(ApiResponse.ok("Issue status updated to " + request.getTargetStatus(), updated));
    }

    @PostMapping("/verify")
    @PreAuthorize("hasAuthority('ROLE_RESIDENT')")
    @Operation(summary = "Resident confirms fix (moves to CLOSED) or disputes fix (moves to REOPENED with reason)")
    public ResponseEntity<ApiResponse<IssueDetailDto>> verifyResolution(
            @PathVariable Long id,
            @Valid @RequestBody VerifyResolutionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {

        Issue issue = issueRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Issue not found with id: " + id));

        User currentUser = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        IssueStatus targetStatus = "CONFIRM".equalsIgnoreCase(request.getAction())
                ? IssueStatus.CLOSED
                : IssueStatus.REOPENED;

        stateMachineService.transitionStatus(
                issue,
                targetStatus,
                currentUser,
                request.getReason(),
                null,
                null,
                request.getReopenImageKey()
        );

        IssueDetailDto updated = issueService.getIssueDetail(id, principal);
        String msg = targetStatus == IssueStatus.CLOSED ? "Issue verified and closed." : "Issue reopened for inspection.";
        return ResponseEntity.ok(ApiResponse.ok(msg, updated));
    }

    @PostMapping("/assign")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Operation(summary = "Admin assigns an unassigned issue to a department and optional field staff member")
    public ResponseEntity<ApiResponse<IssueDetailDto>> assignStaff(
            @PathVariable Long id,
            @Valid @RequestBody AssignStaffRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {

        IssueDetailDto updated = issueService.assignDepartmentAndStaff(
                id,
                request.getDepartmentId(),
                request.getAssignedStaffId(),
                request.getNotes(),
                principal
        );

        return ResponseEntity.ok(ApiResponse.ok("Issue assigned successfully", updated));
    }
}

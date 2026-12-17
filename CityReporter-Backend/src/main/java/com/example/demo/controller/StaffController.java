package com.example.demo.controller;

import com.example.demo.dto.response.IssueDetailDto;
import com.example.demo.dto.response.IssueSummaryDto;
import com.example.demo.dto.response.PagedResponse;
import com.example.demo.exception.BadRequestException;
import com.example.demo.security.UserPrincipal;
import com.example.demo.service.IssueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/staff")
@PreAuthorize("hasAnyAuthority('ROLE_STAFF', 'ROLE_ADMIN')")
@Tag(name = "Staff Operations", description = "Endpoints for municipal field staff task queue")
public class StaffController {

    private final IssueService issueService;

    public StaffController(IssueService issueService) {
        this.issueService = issueService;
    }

    private static final java.util.Set<String> ALLOWED_SORT_FIELDS = java.util.Set.of(
            "createdAt", "updatedAt", "priority", "status", "slaDeadline", "upvoteCount", "id", "title"
    );

    @GetMapping("/assigned")
    @Operation(summary = "Get issues assigned to the authenticated staff member or department queue")
    public ResponseEntity<PagedResponse<IssueSummaryDto>> getAssignedIssues(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "all") String scope,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {

        if (!ALLOWED_SORT_FIELDS.contains(sortBy)) {
            throw new BadRequestException("Unsupported sort field: " + sortBy);
        }
        int clampedSize = Math.max(1, Math.min(size, 100));
        int safePage = Math.max(0, page);
        Sort sort = direction.equalsIgnoreCase("asc") ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(safePage, clampedSize, sort);

        PagedResponse<IssueSummaryDto> results = issueService.getStaffAssignedIssues(
                principal.getId(),
                principal.getDepartmentId(),
                scope,
                pageable
        );
        return ResponseEntity.ok(results);
    }

    @PostMapping("/claim/{id}")
    @PreAuthorize("hasAuthority('ROLE_STAFF')")
    @Operation(summary = "Claim an unassigned issue from the department queue (Field staff only)")
    public ResponseEntity<IssueDetailDto> claimIssue(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(issueService.claimIssue(id, principal));
    }
}

package com.example.demo.controller;

import com.example.demo.dto.request.CreateIssueRequest;
import com.example.demo.dto.response.*;
import com.example.demo.exception.BadRequestException;
import com.example.demo.model.IssueStatus;
import com.example.demo.model.Priority;
import com.example.demo.security.UserPrincipal;
import com.example.demo.service.IssueService;
import com.example.demo.service.SpatialService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/issues")
@Tag(name = "Issues", description = "Endpoints for reporting, viewing, querying, and proximity duplicate detection")
public class IssueController {

    private final IssueService issueService;
    private final SpatialService spatialService;

    public IssueController(IssueService issueService, SpatialService spatialService) {
        this.issueService = issueService;
        this.spatialService = spatialService;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('ROLE_RESIDENT')")
    @Operation(summary = "Report a new city issue with geotag and evidence photos")
    public ResponseEntity<ApiResponse<IssueDetailDto>> createIssue(
            @Valid @RequestBody CreateIssueRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        IssueDetailDto created = issueService.createIssue(request, principal);
        return new ResponseEntity<>(ApiResponse.created("Issue submitted successfully", created), HttpStatus.CREATED);
    }

    @GetMapping("/unresolved")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Operation(summary = "Get all unresolved and open issues across all municipal departments for admin")
    public ResponseEntity<ApiResponse<List<IssueSummaryDto>>> getUnresolvedIssues() {
        List<IssueSummaryDto> issues = issueService.getUnresolvedOpenIssues();
        return ResponseEntity.ok(ApiResponse.ok("Retrieved " + issues.size() + " unresolved open issues", issues));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get detailed issue information including status timeline, attachments, and SLA status")
    public ResponseEntity<ApiResponse<IssueDetailDto>> getIssueById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        IssueDetailDto detail = issueService.getIssueDetail(id, principal);
        return ResponseEntity.ok(ApiResponse.ok(detail));
    }

    private static final java.util.Set<String> ALLOWED_SORT_FIELDS = java.util.Set.of(
            "createdAt", "updatedAt", "priority", "status", "slaDeadline", "upvoteCount", "id", "title"
    );

    private boolean isStaffOnly(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return false;
        boolean hasStaff = principal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_STAFF".equals(a.getAuthority()));
        boolean hasAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        return hasStaff && !hasAdmin;
    }

    @GetMapping
    @Operation(summary = "Search, filter, and paginate city issues with sorting and timeframe")
    public ResponseEntity<PagedResponse<IssueSummaryDto>> searchIssues(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) IssueStatus status,
            @RequestParam(required = false) Priority priority,
            @RequestParam(required = false) Boolean isOverdue,
            @RequestParam(required = false) Boolean unassigned,
            @RequestParam(required = false) String timeRange,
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

        Long effectiveDepartmentId = departmentId;
        if (isStaffOnly(principal)) {
            Long staffDeptId = principal.getDepartmentId();
            if (staffDeptId == null || (departmentId != null && !departmentId.equals(staffDeptId))) {
                return ResponseEntity.ok(PagedResponse.from(Page.empty(pageable)));
            }
            effectiveDepartmentId = staffDeptId;
        }

        PagedResponse<IssueSummaryDto> results = issueService.searchIssues(
                query, categoryId, effectiveDepartmentId, status, priority, isOverdue, unassigned, timeRange, pageable
        );
        return ResponseEntity.ok(results);
    }

    @GetMapping("/nearby")
    @Operation(summary = "Detect duplicate issues within a geographic radius using Haversine calculation")
    public ResponseEntity<ApiResponse<List<NearbyIssueDto>>> checkNearbyDuplicates(
            @RequestParam Double latitude,
            @RequestParam Double longitude,
            @RequestParam Long categoryId,
            @RequestParam(defaultValue = "100.0") Double radiusMeters) {

        List<NearbyIssueDto> duplicates = spatialService.findNearbyIssues(latitude, longitude, categoryId, radiusMeters);
        return ResponseEntity.ok(ApiResponse.ok("Nearby duplicates evaluated", duplicates));
    }

    @PostMapping("/nearby")
    @Operation(summary = "Detect duplicate issues within a geographic radius via POST JSON body")
    public ResponseEntity<ApiResponse<List<NearbyIssueDto>>> checkNearbyDuplicatesPost(
            @RequestBody java.util.Map<String, Object> body) {
        Double latitude = body.get("latitude") instanceof Number ? ((Number) body.get("latitude")).doubleValue() : null;
        Double longitude = body.get("longitude") instanceof Number ? ((Number) body.get("longitude")).doubleValue() : null;
        Long categoryId = body.get("categoryId") instanceof Number ? ((Number) body.get("categoryId")).longValue() : 1L;
        Double radiusMeters = body.containsKey("radiusMeters") && body.get("radiusMeters") instanceof Number ? ((Number) body.get("radiusMeters")).doubleValue() : 100.0;
        List<NearbyIssueDto> duplicates = spatialService.findNearbyIssues(latitude, longitude, categoryId, radiusMeters);
        return ResponseEntity.ok(ApiResponse.ok("Nearby duplicates evaluated", duplicates));
    }

    @GetMapping({"/my-reports", "/my"})
    @PreAuthorize("hasAuthority('ROLE_RESIDENT')")
    @Operation(summary = "Get all issues reported by the authenticated resident")
    public ResponseEntity<PagedResponse<IssueSummaryDto>> getMyReports(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        PagedResponse<IssueSummaryDto> results = issueService.getUserIssues(principal.getId(), pageable);
        return ResponseEntity.ok(results);
    }
}

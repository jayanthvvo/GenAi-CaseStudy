package com.example.demo.controller;

import com.example.demo.dto.request.CategoryRequest;
import com.example.demo.dto.request.DepartmentRequest;
import com.example.demo.dto.response.ApiResponse;
import com.example.demo.dto.response.DashboardAnalyticsDto;
import com.example.demo.dto.response.IssueDeletionResultDto;
import com.example.demo.dto.response.IssueSummaryDto;
import com.example.demo.dto.response.UserDto;
import com.example.demo.security.UserPrincipal;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.model.Category;
import com.example.demo.model.Department;
import com.example.demo.model.Role;
import com.example.demo.model.User;
import com.example.demo.repository.DepartmentRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.AdminAnalyticsService;
import com.example.demo.service.CategoryService;
import com.example.demo.service.DepartmentService;
import com.example.demo.service.IssueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
@Tag(name = "Admin Operations", description = "Endpoints for executive analytics, departments, categories, and staff management")
public class AdminController {

    private final AdminAnalyticsService analyticsService;
    private final DepartmentService departmentService;
    private final CategoryService categoryService;
    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final com.example.demo.service.AuthService authService;
    private final IssueService issueService;

    public AdminController(
            AdminAnalyticsService analyticsService,
            DepartmentService departmentService,
            CategoryService categoryService,
            UserRepository userRepository,
            DepartmentRepository departmentRepository,
            com.example.demo.service.AuthService authService,
            IssueService issueService) {
        this.analyticsService = analyticsService;
        this.departmentService = departmentService;
        this.categoryService = categoryService;
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.authService = authService;
        this.issueService = issueService;
    }

    @GetMapping("/issues/unresolved")
    @Operation(summary = "Get all unresolved and open issues across all municipal departments for admin")
    public ResponseEntity<ApiResponse<List<IssueSummaryDto>>> getUnresolvedIssues() {
        List<IssueSummaryDto> issues = issueService.getUnresolvedOpenIssues();
        return ResponseEntity.ok(ApiResponse.ok("Retrieved " + issues.size() + " unresolved open issues", issues));
    }

    @DeleteMapping("/issues/{id}")
    @Operation(summary = "Permanently delete an issue across all tables and images, notifying the reporter and assigned staff")
    public ResponseEntity<ApiResponse<IssueDeletionResultDto>> deleteIssueHard(
            @PathVariable Long id,
            @RequestParam(required = false) String reason,
            @AuthenticationPrincipal UserPrincipal principal) {
        IssueDeletionResultDto result = issueService.deleteIssueHard(id, reason, principal);
        return ResponseEntity.ok(ApiResponse.ok("Issue permanently deleted", result));
    }

    @GetMapping("/analytics/dashboard")
    @Operation(summary = "Get high-level city analytics, department SLA performance, and monthly trends")
    public ResponseEntity<ApiResponse<DashboardAnalyticsDto>> getDashboardAnalytics(
            @RequestParam(required = false) String timeRange) {
        DashboardAnalyticsDto analytics = analyticsService.getDashboardAnalytics(timeRange);
        return ResponseEntity.ok(ApiResponse.ok(analytics));
    }

    @GetMapping("/departments")
    @Operation(summary = "List all municipal departments")
    public ResponseEntity<ApiResponse<List<Department>>> getDepartments() {
        return ResponseEntity.ok(ApiResponse.ok(departmentService.getAllDepartments()));
    }

    @PostMapping("/departments")
    @Operation(summary = "Create a new municipal department")
    public ResponseEntity<ApiResponse<Department>> createDepartment(@Valid @RequestBody DepartmentRequest request) {
        Department created = departmentService.createDepartment(request);
        return new ResponseEntity<>(ApiResponse.created("Department created", created), HttpStatus.CREATED);
    }

    @PutMapping("/departments/{id}")
    @Operation(summary = "Update an existing municipal department")
    public ResponseEntity<ApiResponse<Department>> updateDepartment(
            @PathVariable Long id,
            @Valid @RequestBody DepartmentRequest request) {
        Department updated = departmentService.updateDepartment(id, request);
        return ResponseEntity.ok(ApiResponse.ok("Department updated", updated));
    }

    @GetMapping("/categories")
    @Operation(summary = "List all active issue categories")
    public ResponseEntity<ApiResponse<List<Category>>> getCategories() {
        return ResponseEntity.ok(ApiResponse.ok(categoryService.getAllActiveCategories()));
    }

    @PostMapping("/categories")
    @Operation(summary = "Create a new issue category")
    public ResponseEntity<ApiResponse<Category>> createCategory(@Valid @RequestBody CategoryRequest request) {
        Category created = categoryService.createCategory(request);
        return new ResponseEntity<>(ApiResponse.created("Category created", created), HttpStatus.CREATED);
    }

    @GetMapping("/users")
    @Operation(summary = "List all system users or filter by role")
    public ResponseEntity<ApiResponse<List<UserDto>>> getUsers(@RequestParam(required = false) Role role) {
        List<User> users = role != null ? userRepository.findByRole(role) : userRepository.findAll();
        List<UserDto> dtos = users.stream().map(UserDto::from).collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.ok(dtos));
    }

    @PutMapping("/users/{id}/role")
    @Operation(summary = "Assign role and optional department to a user")
    public ResponseEntity<ApiResponse<UserDto>> updateUserRole(
            @PathVariable Long id,
            @RequestParam Role role,
            @RequestParam(required = false) Long departmentId,
            @AuthenticationPrincipal com.example.demo.security.UserPrincipal principal) {
        if (principal != null && principal.getId().equals(id) && role != Role.ROLE_ADMIN) {
            throw new com.example.demo.exception.BadRequestException("Administrators cannot demote their own active account");
        }
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        user.setRole(role);
        if (departmentId != null) {
            Department dept = departmentRepository.findById(departmentId)
                    .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + departmentId));
            user.setDepartment(dept);
        } else if (role == Role.ROLE_RESIDENT) {
            user.setDepartment(null);
        }

        User saved = userRepository.save(user);
        return ResponseEntity.ok(ApiResponse.ok("User role updated successfully", UserDto.from(saved)));
    }

    @PostMapping("/users/staff")
    @Operation(summary = "Create and provision a new municipal staff account")
    public ResponseEntity<ApiResponse<UserDto>> createStaff(@Valid @RequestBody com.example.demo.dto.request.CreateStaffRequest request) {
        UserDto created = authService.createStaffUser(request);
        return new ResponseEntity<>(ApiResponse.created("Staff account created successfully", created), HttpStatus.CREATED);
    }
}

package com.example.demo.service;

import com.example.demo.dto.request.CreateIssueRequest;
import com.example.demo.dto.response.*;
import com.example.demo.exception.BadRequestException;
import com.example.demo.exception.ForbiddenException;
import com.example.demo.exception.InvalidStateTransitionException;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.exception.UnauthorizedException;
import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.example.demo.security.UserPrincipal;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.Year;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

@Service
public class IssueService {

    private final IssueRepository issueRepository;
    private final CategoryRepository categoryRepository;
    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    private final IssueAttachmentRepository attachmentRepository;
    private final IssueStatusHistoryRepository statusHistoryRepository;
    private final IssueCommentRepository commentRepository;
    private final IssueUpvoteRepository upvoteRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationService notificationService;
    private final FileStorageService fileStorageService;

    public IssueService(
            IssueRepository issueRepository,
            CategoryRepository categoryRepository,
            DepartmentRepository departmentRepository,
            UserRepository userRepository,
            IssueAttachmentRepository attachmentRepository,
            IssueStatusHistoryRepository statusHistoryRepository,
            IssueCommentRepository commentRepository,
            IssueUpvoteRepository upvoteRepository,
            NotificationRepository notificationRepository,
            NotificationService notificationService,
            FileStorageService fileStorageService) {
        this.issueRepository = issueRepository;
        this.categoryRepository = categoryRepository;
        this.departmentRepository = departmentRepository;
        this.userRepository = userRepository;
        this.attachmentRepository = attachmentRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.commentRepository = commentRepository;
        this.upvoteRepository = upvoteRepository;
        this.notificationRepository = notificationRepository;
        this.notificationService = notificationService;
        this.fileStorageService = fileStorageService;
    }

    public static final double BENGALURU_MIN_LAT = 12.75;
    public static final double BENGALURU_MAX_LAT = 13.25;
    public static final double BENGALURU_MIN_LON = 77.40;
    public static final double BENGALURU_MAX_LON = 77.85;

    public static boolean isInsideBengaluru(Double lat, Double lon) {
        if (lat == null || lon == null) return false;
        return lat >= BENGALURU_MIN_LAT && lat <= BENGALURU_MAX_LAT
                && lon >= BENGALURU_MIN_LON && lon <= BENGALURU_MAX_LON;
    }

    @Transactional
    public IssueDetailDto createIssue(CreateIssueRequest request, UserPrincipal principal) {
        if (!isInsideBengaluru(request.getLatitude(), request.getLongitude())) {
            throw new BadRequestException("Issues can only be reported within Bengaluru municipal limits (Lat: "
                    + BENGALURU_MIN_LAT + " to " + BENGALURU_MAX_LAT + ", Lon: " + BENGALURU_MIN_LON + " to " + BENGALURU_MAX_LON
                    + "). Please pin a location inside Bengaluru.");
        }

        User resident = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Resident user not found"));

        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + request.getCategoryId()));

        Department department = category.getDepartment();

        SpatialService.WaterBody waterBody = SpatialService.findWaterBodyAt(request.getLatitude(), request.getLongitude());
        if (waterBody != null && SpatialService.isCategoryIncompatibleWithWater(category.getCode(), category.getName(), department != null ? department.getCode() : null)) {
            throw new BadRequestException("The selected location falls inside " + waterBody.name() + " (water body). "
                    + "Land-based issues (potholes, road damage, streetlights, electric poles) cannot be reported inside a lake. "
                    + "If this is water pollution, sewage discharge, or garbage dumping, please report under Water & Drainage Works or Sanitation.");
        }

        Issue issue = new Issue();
        issue.setTrackingNumber(generateTrackingNumber());
        issue.setTitle(request.getTitle().trim());
        issue.setDescription(request.getDescription().trim());
        issue.setCategory(category);
        issue.setDepartment(department);
        issue.setPriority(request.getPriority() != null ? request.getPriority() : category.getDefaultPriority());
        issue.setStatus(IssueStatus.REPORTED);
        issue.setResident(resident);
        issue.setAddressText(request.getAddressText());
        issue.setLatitude(request.getLatitude());
        issue.setLongitude(request.getLongitude());

        // SLA calculation
        int slaHours = category.getSlaHours() != null ? category.getSlaHours() : department.getDefaultSlaHours();
        issue.setSlaDeadline(LocalDateTime.now().plusHours(slaHours));
        issue.setIsOverdue(false);

        Issue savedIssue = issueRepository.save(issue);

        // Record Initial Attachments
        if (request.getAttachmentKeys() != null && !request.getAttachmentKeys().isEmpty()) {
            for (String fileKey : request.getAttachmentKeys()) {
                IssueAttachment attachment = new IssueAttachment(
                        savedIssue,
                        "/api/v1/media/download/" + fileKey,
                        fileKey,
                        "image/jpeg",
                        null,
                        AttachmentType.INITIAL_EVIDENCE,
                        resident
                );
                attachmentRepository.save(attachment);
            }
        }

        // Initial Status History
        IssueStatusHistory initialHistory = new IssueStatusHistory(
                savedIssue,
                null,
                IssueStatus.REPORTED,
                resident,
                "Issue reported by citizen"
        );
        statusHistoryRepository.save(initialHistory);

        // Dispatch Notification
        notificationService.sendNotification(
                resident,
                savedIssue,
                "Issue Reported: " + savedIssue.getTrackingNumber(),
                "Your issue '" + savedIssue.getTitle() + "' has been submitted successfully and routed to " + department.getName(),
                NotificationType.STATUS_CHANGE
        );

        return getIssueDetail(savedIssue.getId(), principal);
    }

    private boolean isStaffOnly(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return false;
        boolean hasStaff = principal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_STAFF".equals(a.getAuthority()));
        boolean hasAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        return hasStaff && !hasAdmin;
    }

    @Transactional(readOnly = true)
    public IssueDetailDto getIssueDetail(Long issueId, UserPrincipal principal) {
        Issue issue = issueRepository.findById(issueId)
                .orElseThrow(() -> new ResourceNotFoundException("Issue not found with id: " + issueId));

        if (isStaffOnly(principal)) {
            if (principal.getDepartmentId() == null || issue.getDepartment() == null
                    || !issue.getDepartment().getId().equals(principal.getDepartmentId())) {
                throw new ForbiddenException("Access denied: staff members can only view issues in their assigned department.");
            }
        }

        IssueDetailDto dto = new IssueDetailDto();
        dto.setId(issue.getId());
        dto.setTrackingNumber(issue.getTrackingNumber());
        dto.setTitle(issue.getTitle());
        dto.setDescription(issue.getDescription());

        if (issue.getCategory() != null) {
            dto.setCategoryId(issue.getCategory().getId());
            dto.setCategoryName(issue.getCategory().getName());
        }
        if (issue.getDepartment() != null) {
            dto.setDepartmentId(issue.getDepartment().getId());
            dto.setDepartmentName(issue.getDepartment().getName());
            dto.setDepartmentContactEmail(issue.getDepartment().getContactEmail());
        }

        dto.setPriority(issue.getPriority());
        dto.setStatus(issue.getStatus());

        if (issue.getResident() != null) {
            dto.setResidentId(issue.getResident().getId());
            dto.setResidentName(issue.getResident().getFullName());
            dto.setResidentEmail(issue.getResident().getEmail());
        }

        if (issue.getAssignedStaff() != null) {
            dto.setAssignedStaffId(issue.getAssignedStaff().getId());
            dto.setAssignedStaffName(issue.getAssignedStaff().getFullName());
            dto.setAssignedStaffEmail(issue.getAssignedStaff().getEmail());
        }

        dto.setAddressText(issue.getAddressText());
        dto.setLatitude(issue.getLatitude());
        dto.setLongitude(issue.getLongitude());
        dto.setUpvoteCount(issue.getUpvoteCount());

        // SLA Details
        dto.setSlaDeadline(issue.getSlaDeadline());
        dto.setIsOverdue(issue.getIsOverdue());
        if (issue.getSlaDeadline() != null) {
            Duration duration = Duration.between(LocalDateTime.now(), issue.getSlaDeadline());
            dto.setRemainingSlaHours(Math.round(duration.toMinutes() / 60.0 * 10.0) / 10.0);
        }
        if (issue.getResolvedAt() != null && issue.getSlaDeadline() != null) {
            dto.setResolvedWithinSla(!issue.getResolvedAt().isAfter(issue.getSlaDeadline()));
        }

        dto.setResolutionNotes(issue.getResolutionNotes());
        dto.setResolvedAt(issue.getResolvedAt());
        dto.setClosedAt(issue.getClosedAt());
        dto.setReopenCount(issue.getReopenCount());
        dto.setCreatedAt(issue.getCreatedAt());
        dto.setUpdatedAt(issue.getUpdatedAt());

        // Attachments
        List<IssueAttachment> attachments = attachmentRepository.findByIssueId(issue.getId());
        for (IssueAttachment att : attachments) {
            AttachmentDto attDto = AttachmentDto.from(att);
            if (att.getAttachmentType() == AttachmentType.INITIAL_EVIDENCE) {
                dto.getInitialEvidence().add(attDto);
            } else if (att.getAttachmentType() == AttachmentType.RESOLUTION_PROOF_BEFORE) {
                dto.setBeforeImage(attDto);
            } else if (att.getAttachmentType() == AttachmentType.RESOLUTION_PROOF_AFTER) {
                dto.setAfterImage(attDto);
            } else if (att.getAttachmentType() == AttachmentType.REOPEN_EVIDENCE) {
                dto.getReopenEvidence().add(attDto);
            }
        }

        // Timeline
        List<IssueStatusHistory> histories = statusHistoryRepository.findByIssueIdOrderByCreatedAtAsc(issue.getId());
        dto.setStatusTimeline(histories.stream().map(StatusHistoryDto::from).collect(Collectors.toList()));

        // Comments
        boolean isStaffOrAdmin = principal != null && (
                principal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_STAFF") || a.getAuthority().equals("ROLE_ADMIN"))
        );

        List<IssueComment> comments = isStaffOrAdmin
                ? commentRepository.findByIssueIdOrderByCreatedAtAsc(issue.getId())
                : commentRepository.findByIssueIdAndIsInternalNoteFalseOrderByCreatedAtAsc(issue.getId());

        dto.setComments(comments.stream().map(CommentDto::from).collect(Collectors.toList()));

        // User interactions & permissions
        if (principal != null) {
            dto.setHasUserUpvoted(upvoteRepository.existsByIssueIdAndUserId(issue.getId(), principal.getId()));

            boolean isOwner = issue.getResident() != null && issue.getResident().getId().equals(principal.getId());
            boolean isAssigned = issue.getAssignedStaff() != null && issue.getAssignedStaff().getId().equals(principal.getId());
            boolean isSameDeptStaff = issue.getDepartment() != null && principal.getDepartmentId() != null && issue.getDepartment().getId().equals(principal.getDepartmentId());
            boolean isAdmin = principal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));

            dto.setCanConfirmOrReopen(issue.getStatus() == IssueStatus.RESOLVED && isOwner);
            boolean canStaffUpdate = issue.getAssignedStaff() != null ? isAssigned : isSameDeptStaff;
            dto.setCanUpdateStatus(isAdmin || canStaffUpdate);
        }

        return dto;
    }

    @Transactional(readOnly = true)
    public PagedResponse<IssueSummaryDto> searchIssues(
            String query,
            Long categoryId,
            Long departmentId,
            IssueStatus status,
            Priority priority,
            Boolean isOverdue,
            Pageable pageable) {
        return searchIssues(query, categoryId, departmentId, status, priority, isOverdue, null, pageable);
    }

    @Transactional(readOnly = true)
    public PagedResponse<IssueSummaryDto> searchIssues(
            String query,
            Long categoryId,
            Long departmentId,
            IssueStatus status,
            Priority priority,
            Boolean isOverdue,
            Boolean unassigned,
            Pageable pageable) {
        return searchIssues(query, categoryId, departmentId, status, priority, isOverdue, unassigned, null, pageable);
    }

    @Transactional(readOnly = true)
    public PagedResponse<IssueSummaryDto> searchIssues(
            String query,
            Long categoryId,
            Long departmentId,
            IssueStatus status,
            Priority priority,
            Boolean isOverdue,
            Boolean unassigned,
            String timeRange,
            Pageable pageable) {

        Specification<Issue> spec = (root, cq, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (query != null && !query.isBlank()) {
                String likeTerm = "%" + query.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), likeTerm),
                        cb.like(cb.lower(root.get("description")), likeTerm),
                        cb.like(cb.lower(root.get("trackingNumber")), likeTerm),
                        cb.like(cb.lower(root.get("addressText")), likeTerm)
                ));
            }

            if (categoryId != null) {
                predicates.add(cb.equal(root.get("category").get("id"), categoryId));
            }

            if (departmentId != null) {
                predicates.add(cb.equal(root.get("department").get("id"), departmentId));
            }

            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }

            if (priority != null) {
                predicates.add(cb.equal(root.get("priority"), priority));
            }

            if (isOverdue != null) {
                predicates.add(cb.equal(root.get("isOverdue"), isOverdue));
            }

            if (unassigned != null) {
                if (unassigned) {
                    predicates.add(cb.isNull(root.get("assignedStaff")));
                } else {
                    predicates.add(cb.isNotNull(root.get("assignedStaff")));
                }
            }

            if (timeRange != null && !timeRange.isBlank() && !"all".equalsIgnoreCase(timeRange)) {
                LocalDateTime now = LocalDateTime.now();
                if ("today".equalsIgnoreCase(timeRange)) {
                    LocalDateTime startOfDay = now.toLocalDate().atStartOfDay();
                    predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), startOfDay));
                } else if ("week".equalsIgnoreCase(timeRange) || "this_week".equalsIgnoreCase(timeRange)) {
                    LocalDateTime startOfWeek = now.toLocalDate().minusDays(7).atStartOfDay();
                    predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), startOfWeek));
                } else if ("month".equalsIgnoreCase(timeRange) || "this_month".equalsIgnoreCase(timeRange)) {
                    LocalDateTime startOfMonth = now.toLocalDate().minusDays(30).atStartOfDay();
                    predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), startOfMonth));
                } else if ("year".equalsIgnoreCase(timeRange) || "this_year".equalsIgnoreCase(timeRange)) {
                    LocalDateTime startOfYear = now.withDayOfYear(1).toLocalDate().atStartOfDay();
                    predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), startOfYear));
                }
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<Issue> page = issueRepository.findAll(spec, pageable);
        return PagedResponse.from(page.map(issue -> {
            List<IssueAttachment> atts = attachmentRepository.findByIssueIdAndAttachmentType(issue.getId(), AttachmentType.INITIAL_EVIDENCE);
            String thumb = atts.isEmpty() ? null : atts.get(0).getFileUrl();
            return IssueSummaryDto.from(issue, thumb);
        }));
    }

    @Transactional(readOnly = true)
    public PagedResponse<IssueSummaryDto> getUserIssues(Long userId, Pageable pageable) {
        Page<Issue> page = issueRepository.findByResidentId(userId, pageable);
        return PagedResponse.from(page.map(issue -> {
            List<IssueAttachment> atts = attachmentRepository.findByIssueIdAndAttachmentType(issue.getId(), AttachmentType.INITIAL_EVIDENCE);
            String thumb = atts.isEmpty() ? null : atts.get(0).getFileUrl();
            return IssueSummaryDto.from(issue, thumb);
        }));
    }

    @Transactional(readOnly = true)
    public PagedResponse<IssueSummaryDto> getStaffAssignedIssues(Long staffId, Long departmentId, String scope, Pageable pageable) {
        Page<Issue> page;
        List<IssueStatus> terminalStatuses = List.of(IssueStatus.RESOLVED, IssueStatus.CLOSED, IssueStatus.REJECTED);
        if ("me".equalsIgnoreCase(scope)) {
            page = departmentId != null
                    ? issueRepository.findByAssignedStaffIdAndDepartmentId(staffId, departmentId, pageable)
                    : issueRepository.findByAssignedStaffId(staffId, pageable);
        } else if ("dept".equalsIgnoreCase(scope)) {
            if (departmentId == null) {
                page = Page.empty(pageable);
            } else {
                page = issueRepository.findByDepartmentIdAndStatusNotIn(departmentId, terminalStatuses, pageable);
            }
        } else if (departmentId != null) {
            page = issueRepository.findStaffAndDepartmentQueue(staffId, departmentId, pageable);
        } else {
            page = Page.empty(pageable);
        }

        return PagedResponse.from(page.map(issue -> {
            List<IssueAttachment> atts = attachmentRepository.findByIssueIdAndAttachmentType(issue.getId(), AttachmentType.INITIAL_EVIDENCE);
            String thumb = atts.isEmpty() ? null : atts.get(0).getFileUrl();
            return IssueSummaryDto.from(issue, thumb);
        }));
    }

    @Transactional
    public IssueDetailDto claimIssue(Long issueId, UserPrincipal staffPrincipal) {
        Issue issue = issueRepository.findById(issueId)
                .orElseThrow(() -> new ResourceNotFoundException("Issue not found with id: " + issueId));

        User staff = userRepository.findById(staffPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Staff user not found"));

        if (staff.getRole() != Role.ROLE_STAFF) {
            throw new ForbiddenException("Only field staff members can claim issues. Administrators can assign tickets to staff.");
        }

        if (issue.getStatus() == IssueStatus.CLOSED || issue.getStatus() == IssueStatus.RESOLVED || issue.getStatus() == IssueStatus.REJECTED) {
            throw new BadRequestException("Cannot claim ticket #" + issueId + " because it is already " + issue.getStatus() + ". Only open or in-review tickets can be claimed.");
        }

        if (issue.getDepartment() != null && (staff.getDepartment() == null
                || !issue.getDepartment().getId().equals(staff.getDepartment().getId()))) {
            throw new ForbiddenException("Cannot claim issue belonging to another department (" + issue.getDepartment().getName() + ")");
        }

        if (issue.getAssignedStaff() != null && !issue.getAssignedStaff().getId().equals(staff.getId())) {
            throw new BadRequestException("Ticket #" + issueId + " is already assigned to " + issue.getAssignedStaff().getFullName() + ".");
        }

        IssueStatus previousStatus = issue.getStatus();
        issue.setAssignedStaff(staff);
        if (issue.getStatus() == IssueStatus.REPORTED || issue.getStatus() == IssueStatus.UNDER_REVIEW || issue.getStatus() == IssueStatus.REOPENED) {
            issue.setStatus(IssueStatus.ASSIGNED);
        }

        Issue saved = issueRepository.save(issue);

        IssueStatusHistory history = new IssueStatusHistory(
                saved,
                previousStatus,
                saved.getStatus(),
                staff,
                "Claimed by staff member: " + staff.getFullName()
        );
        statusHistoryRepository.save(history);

        return getIssueDetail(saved.getId(), staffPrincipal);
    }

    @Transactional
    public IssueDetailDto assignDepartmentAndStaff(Long issueId, Long departmentId, Long staffId, String notes, UserPrincipal adminPrincipal) {
        Issue issue = issueRepository.findById(issueId)
                .orElseThrow(() -> new ResourceNotFoundException("Issue not found with id: " + issueId));

        if (issue.getStatus() == IssueStatus.RESOLVED || issue.getStatus() == IssueStatus.CLOSED || issue.getStatus() == IssueStatus.REJECTED) {
            throw new InvalidStateTransitionException(
                    "Cannot assign ticket #" + issueId + " in terminal status " + issue.getStatus());
        }

        if (issue.getAssignedStaff() != null) {
            throw new InvalidStateTransitionException(
                    "Ticket #" + issueId + " is already assigned to "
                            + issue.getAssignedStaff().getFullName()
                            + ". Staff reassignment is disabled.");
        }

        User adminUser = userRepository.findById(adminPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Admin user not found"));

        Department department = departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + departmentId));

        issue.setDepartment(department);

        User staff = null;
        if (staffId != null) {
            staff = userRepository.findById(staffId)
                    .orElseThrow(() -> new ResourceNotFoundException("Staff member not found with id: " + staffId));

            if (staff.getRole() != Role.ROLE_STAFF && staff.getRole() != Role.ROLE_ADMIN) {
                throw new BadRequestException("Assigned user must have STAFF or ADMIN role");
            }
            issue.setAssignedStaff(staff);
        } else {
            issue.setAssignedStaff(null);
        }

        IssueStatus previousStatus = issue.getStatus();
        if (issue.getStatus() == IssueStatus.REPORTED || issue.getStatus() == IssueStatus.UNDER_REVIEW || issue.getStatus() == IssueStatus.REOPENED) {
            issue.setStatus(IssueStatus.ASSIGNED);
        }

        Issue saved = issueRepository.save(issue);

        // Audit entry
        String auditMsg = "Assigned to department: " + department.getName() + (staff != null ? " and staff: " + staff.getFullName() : " (Department Queue)");
        if (notes != null && !notes.isBlank()) {
            auditMsg += " (Note: " + notes.trim() + ")";
        }

        IssueStatusHistory history = new IssueStatusHistory(
                saved,
                previousStatus,
                saved.getStatus(),
                adminUser,
                auditMsg
        );
        statusHistoryRepository.save(history);

        // Notify Staff
        if (staff != null) {
            notificationService.sendNotification(
                    staff,
                    saved,
                    "New Issue Assigned: " + saved.getTrackingNumber(),
                    "You have been assigned issue: " + saved.getTitle(),
                    NotificationType.ASSIGNMENT
            );
        }

        // Notify Resident
        notificationService.sendNotification(
                saved.getResident(),
                saved,
                "Issue Routed: " + saved.getTrackingNumber(),
                "Your issue has been assigned to " + department.getName(),
                NotificationType.STATUS_CHANGE
        );

        return getIssueDetail(saved.getId(), adminPrincipal);
    }

    @Transactional(readOnly = true)
    public List<IssueSummaryDto> getUnresolvedOpenIssues() {
        List<IssueStatus> terminalStatuses = List.of(IssueStatus.RESOLVED, IssueStatus.CLOSED, IssueStatus.REJECTED);
        List<Issue> unresolved = issueRepository.findUnresolvedIssues(terminalStatuses);
        return unresolved.stream().map(issue -> {
            String thumb = attachmentRepository.findByIssueId(issue.getId()).stream()
                    .filter(a -> a.getAttachmentType() == AttachmentType.INITIAL_EVIDENCE)
                    .map(IssueAttachment::getFileUrl)
                    .findFirst().orElse(null);
            return IssueSummaryDto.from(issue, thumb);
        }).collect(Collectors.toList());
    }

    @Transactional
    public IssueDeletionResultDto deleteIssueHard(Long issueId, String reason, UserPrincipal adminPrincipal) {
        if (adminPrincipal == null) {
            throw new UnauthorizedException("Administrator authentication required");
        }
        boolean isAdmin = adminPrincipal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        if (!isAdmin) {
            throw new ForbiddenException("Only administrators can permanently delete issues");
        }

        Issue issue = issueRepository.findById(issueId)
                .orElseThrow(() -> new ResourceNotFoundException("Issue not found with id: " + issueId));

        String trackingNumber = issue.getTrackingNumber();
        String title = issue.getTitle();
        IssueStatus previousStatus = issue.getStatus();
        User resident = issue.getResident();
        User assignedStaff = issue.getAssignedStaff();
        boolean wasInWork = previousStatus == IssueStatus.IN_PROGRESS
                || previousStatus == IssueStatus.ON_HOLD
                || previousStatus == IssueStatus.ASSIGNED
                || previousStatus == IssueStatus.REOPENED
                || assignedStaff != null;

        String cleanReason = (reason != null && !reason.isBlank()) ? reason.trim() : null;
        String adminLabel = adminPrincipal.getFullName() != null ? adminPrincipal.getFullName() : "Administrator";

        // 1. Snapshot attachment fileKeys before wiping attachment rows
        List<IssueAttachment> attachments = attachmentRepository.findByIssueId(issueId);
        int deletedAttachmentsCount = attachments.size();
        Set<String> candidateKeys = new LinkedHashSet<>();
        for (IssueAttachment att : attachments) {
            if (att.getFileKey() != null && !att.getFileKey().isBlank()) {
                candidateKeys.add(att.getFileKey().trim());
            }
        }

        // 2. Hard delete all child tables referencing issue_id, then delete the issue itself
        notificationRepository.deleteByIssueId(issueId);
        statusHistoryRepository.deleteByIssueId(issueId);
        attachmentRepository.deleteByIssueId(issueId);
        commentRepository.deleteByIssueId(issueId);
        upvoteRepository.deleteByIssueId(issueId);
        issueRepository.delete(issue);
        issueRepository.flush();

        // 3. Delete physical uploaded image files once transaction commits (skip any shared key)
        List<String> keysToDelete = new ArrayList<>();
        for (String key : candidateKeys) {
            if (attachmentRepository.countByFileKey(key) == 0) {
                keysToDelete.add(key);
            }
        }
        if (!keysToDelete.isEmpty()) {
            Runnable diskCleanup = () -> keysToDelete.forEach(fileStorageService::deleteFile);
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        diskCleanup.run();
                    }
                });
            } else {
                diskCleanup.run();
            }
        }

        // 4. Send detached (issue = null) notifications to reporter and assigned field staff (if any)
        boolean residentNotified = false;
        String residentName = null;
        if (resident != null) {
            residentName = resident.getFullName();
            String residentMsg = "Your reported issue '" + title + "' (" + trackingNumber
                    + ") has been permanently deleted by " + adminLabel + "."
                    + (cleanReason != null ? " Reason: " + cleanReason : "");
            notificationService.sendNotification(
                    resident,
                    null,
                    "Issue Deleted: " + trackingNumber,
                    residentMsg,
                    NotificationType.STATUS_CHANGE
            );
            residentNotified = true;
        }

        boolean staffNotified = false;
        String assignedStaffName = null;
        if (assignedStaff != null) {
            assignedStaffName = assignedStaff.getFullName();
            boolean sameAsResident = resident != null && assignedStaff.getId().equals(resident.getId());
            if (!sameAsResident) {
                String staffMsg = "Work order '" + title + "' (" + trackingNumber
                        + ", previous status: " + previousStatus + ") assigned to you was permanently deleted by "
                        + adminLabel + "."
                        + (cleanReason != null ? " Reason: " + cleanReason : "");
                notificationService.sendNotification(
                        assignedStaff,
                        null,
                        "Assigned Ticket Deleted: " + trackingNumber,
                        staffMsg,
                        NotificationType.STATUS_CHANGE
                );
            }
            staffNotified = true;
        }

        IssueDeletionResultDto result = new IssueDeletionResultDto();
        result.setIssueId(issueId);
        result.setTrackingNumber(trackingNumber);
        result.setTitle(title);
        result.setPreviousStatus(previousStatus);
        result.setWasInWork(wasInWork);
        result.setResidentNotified(residentNotified);
        result.setResidentName(residentName);
        result.setStaffNotified(staffNotified);
        result.setAssignedStaffName(assignedStaffName);
        result.setDeletedAttachmentsCount(deletedAttachmentsCount);
        result.setDeletedImageFilesCount(keysToDelete.size());
        return result;
    }

    private String generateTrackingNumber() {
        int year = Year.now().getValue();
        int randomDigits = ThreadLocalRandom.current().nextInt(10000, 99999);
        return String.format("ISS-%d-%05d", year, randomDigits);
    }
}

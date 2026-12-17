package com.example.demo.service;

import com.example.demo.exception.BadRequestException;
import com.example.demo.exception.ForbiddenException;
import com.example.demo.exception.InvalidStateTransitionException;
import com.example.demo.model.*;
import com.example.demo.repository.IssueAttachmentRepository;
import com.example.demo.repository.IssueRepository;
import com.example.demo.repository.IssueStatusHistoryRepository;
import com.example.demo.security.UserPrincipal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class IssueStateMachineService {

    private final IssueRepository issueRepository;
    private final IssueStatusHistoryRepository statusHistoryRepository;
    private final IssueAttachmentRepository attachmentRepository;
    private final NotificationService notificationService;
    private final int resolutionGracePeriodDays;

    public IssueStateMachineService(
            IssueRepository issueRepository,
            IssueStatusHistoryRepository statusHistoryRepository,
            IssueAttachmentRepository attachmentRepository,
            NotificationService notificationService,
            @Value("${app.issue.resolution-grace-period-days:7}") int resolutionGracePeriodDays) {
        this.issueRepository = issueRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.attachmentRepository = attachmentRepository;
        this.notificationService = notificationService;
        this.resolutionGracePeriodDays = resolutionGracePeriodDays;
    }

    private static final Map<IssueStatus, Set<IssueStatus>> ALLOWED_TRANSITIONS = new EnumMap<>(IssueStatus.class);

    static {
        ALLOWED_TRANSITIONS.put(IssueStatus.REPORTED, Set.of(IssueStatus.UNDER_REVIEW, IssueStatus.REJECTED));
        ALLOWED_TRANSITIONS.put(IssueStatus.UNDER_REVIEW, Set.of(IssueStatus.ASSIGNED, IssueStatus.REJECTED));
        ALLOWED_TRANSITIONS.put(IssueStatus.ASSIGNED, Set.of(IssueStatus.IN_PROGRESS, IssueStatus.ASSIGNED));
        ALLOWED_TRANSITIONS.put(IssueStatus.IN_PROGRESS, Set.of(IssueStatus.ON_HOLD, IssueStatus.RESOLVED));
        ALLOWED_TRANSITIONS.put(IssueStatus.ON_HOLD, Set.of(IssueStatus.IN_PROGRESS));
        ALLOWED_TRANSITIONS.put(IssueStatus.RESOLVED, Set.of(IssueStatus.CLOSED, IssueStatus.REOPENED));
        ALLOWED_TRANSITIONS.put(IssueStatus.REOPENED, Set.of(IssueStatus.ASSIGNED, IssueStatus.IN_PROGRESS));
        ALLOWED_TRANSITIONS.put(IssueStatus.CLOSED, Collections.emptySet());
        ALLOWED_TRANSITIONS.put(IssueStatus.REJECTED, Collections.emptySet());
    }

    @Transactional
    public Issue transitionStatus(
            Issue issue,
            IssueStatus targetStatus,
            User currentUser,
            String reasonNote,
            String resolutionNotes,
            String beforeImageKey,
            String afterImageKey) {

        IssueStatus currentStatus = issue.getStatus();

        // Check if transition is valid in the FSM
        Set<IssueStatus> validNextStates = ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Collections.emptySet());
        if (!validNextStates.contains(targetStatus)) {
            throw new InvalidStateTransitionException(
                    String.format("Cannot transition issue '%s' from status '%s' to '%s'. Valid next states: %s",
                            issue.getTrackingNumber(), currentStatus, targetStatus, validNextStates)
            );
        }

        // Role & Guard Validations
        validateRoleAndGuards(issue, currentStatus, targetStatus, currentUser, reasonNote, resolutionNotes, beforeImageKey, afterImageKey);

        // Apply State Effects
        issue.setStatus(targetStatus);

        if (targetStatus == IssueStatus.RESOLVED) {
            issue.setResolvedAt(LocalDateTime.now());
            issue.setResolutionNotes(resolutionNotes);
            saveResolutionProof(issue, currentUser, beforeImageKey, afterImageKey);
        } else if (targetStatus == IssueStatus.CLOSED) {
            issue.setClosedAt(LocalDateTime.now());
        } else if (targetStatus == IssueStatus.REOPENED) {
            issue.setReopenCount(issue.getReopenCount() + 1);
            issue.setPriority(Priority.HIGH); // Elevated on reopen
            issue.setResolvedAt(null);
            issue.setResolutionNotes(null);
            saveReopenProof(issue, currentUser, afterImageKey);
        }

        Issue savedIssue = issueRepository.save(issue);

        // Record Audit History
        IssueStatusHistory history = new IssueStatusHistory(
                savedIssue,
                currentStatus,
                targetStatus,
                currentUser,
                reasonNote != null && !reasonNote.isBlank() ? reasonNote.trim() : "Transitioned to " + targetStatus
        );
        statusHistoryRepository.save(history);

        // Dispatch Notifications
        dispatchStatusNotifications(savedIssue, currentStatus, targetStatus);

        return savedIssue;
    }

    private void validateRoleAndGuards(
            Issue issue,
            IssueStatus from,
            IssueStatus to,
            User user,
            String reasonNote,
            String resolutionNotes,
            String beforeImageKey,
            String afterImageKey) {

        Role role = user.getRole();

        // 1. REJECTED: Only ADMIN, reason note required
        if (to == IssueStatus.REJECTED) {
            if (role != Role.ROLE_ADMIN) {
                throw new ForbiddenException("Only administrators can reject issues");
            }
            if (reasonNote == null || reasonNote.trim().length() < 10) {
                throw new BadRequestException("A detailed rejection reason of at least 10 characters is required");
            }
        }

        // 2. UNDER_REVIEW or ASSIGNED: Only ADMIN
        if ((to == IssueStatus.UNDER_REVIEW || to == IssueStatus.ASSIGNED) && role != Role.ROLE_ADMIN) {
            throw new ForbiddenException("Only administrators can move issues to " + to);
        }

        // 3. IN_PROGRESS or ON_HOLD: Strictly Assigned Staff, Unassigned Dept Pool, or Admin
        if (to == IssueStatus.IN_PROGRESS || to == IssueStatus.ON_HOLD) {
            if (role != Role.ROLE_ADMIN && role != Role.ROLE_STAFF) {
                throw new ForbiddenException("Only assigned staff or administrators can update progress");
            }
            if (role == Role.ROLE_STAFF) {
                boolean isAssigned = issue.getAssignedStaff() != null && issue.getAssignedStaff().getId().equals(user.getId());
                boolean isInSameDept = issue.getDepartment() != null && user.getDepartment() != null && issue.getDepartment().getId().equals(user.getDepartment().getId());

                if (issue.getAssignedStaff() != null && !isAssigned) {
                    throw new ForbiddenException(String.format("Strict Assignment Enforced: This issue is assigned to %s. Only the assigned officer or an administrator can update its progress.", issue.getAssignedStaff().getFullName()));
                }
                if (issue.getAssignedStaff() == null && !isInSameDept) {
                    throw new ForbiddenException("Only staff belonging to the " + (issue.getDepartment() != null ? issue.getDepartment().getName() : "assigned") + " department can work on this issue");
                }
                if (issue.getAssignedStaff() == null && isInSameDept) {
                    issue.setAssignedStaff(user);
                }
            }
            if (to == IssueStatus.ON_HOLD && (reasonNote == null || reasonNote.trim().isEmpty())) {
                throw new BadRequestException("A reason must be provided when placing an issue ON_HOLD");
            }
        }

        // 4. RESOLVED: Requires Resolution Notes and Both Before & After image proofs
        if (to == IssueStatus.RESOLVED) {
            if (role != Role.ROLE_ADMIN && role != Role.ROLE_STAFF) {
                throw new ForbiddenException("Only assigned staff or administrators can mark an issue as RESOLVED");
            }
            if (role == Role.ROLE_STAFF) {
                boolean isAssigned = issue.getAssignedStaff() != null && issue.getAssignedStaff().getId().equals(user.getId());
                boolean isInSameDept = issue.getDepartment() != null && user.getDepartment() != null && issue.getDepartment().getId().equals(user.getDepartment().getId());

                if (issue.getAssignedStaff() != null && !isAssigned) {
                    throw new ForbiddenException(String.format("Strict Assignment Enforced: This issue is assigned to %s. Only the assigned officer or an administrator can resolve this issue.", issue.getAssignedStaff().getFullName()));
                }
                if (issue.getAssignedStaff() == null && !isInSameDept) {
                    throw new ForbiddenException("Only staff belonging to the " + (issue.getDepartment() != null ? issue.getDepartment().getName() : "assigned") + " department can resolve this issue");
                }
                if (issue.getAssignedStaff() == null && isInSameDept) {
                    issue.setAssignedStaff(user);
                }
            }
            if (resolutionNotes == null || resolutionNotes.trim().length() < 10) {
                throw new BadRequestException("Resolution notes of at least 10 characters are required");
            }
            if (beforeImageKey == null || beforeImageKey.isBlank() || afterImageKey == null || afterImageKey.isBlank()) {
                throw new BadRequestException("Both Before-fix and After-fix image proofs are required to resolve an issue");
            }
        }

        // 5. CLOSED: Strictly the user who raised the issue confirming resolution
        if (to == IssueStatus.CLOSED) {
            if (issue.getResident() == null || !issue.getResident().getId().equals(user.getId())) {
                throw new ForbiddenException("Only the user who raised this issue can confirm resolution");
            }
        }

        // 6. REOPENED: Strictly the user who raised the issue disputing within grace period
        if (to == IssueStatus.REOPENED) {
            if (issue.getResident() == null || !issue.getResident().getId().equals(user.getId())) {
                throw new ForbiddenException("Only the user who raised this issue can dispute and reopen it");
            }
            if (issue.getResolvedAt() == null || issue.getResolvedAt().plusDays(resolutionGracePeriodDays).isBefore(LocalDateTime.now())) {
                throw new BadRequestException(
                        String.format("Issue can only be reopened within %d days of resolution date", resolutionGracePeriodDays)
                );
            }
            if (reasonNote == null || reasonNote.trim().length() < 10) {
                throw new BadRequestException("A valid explanation of at least 10 characters is required to reopen an issue");
            }
        }
    }

    private void saveResolutionProof(Issue issue, User user, String beforeImageKey, String afterImageKey) {
        if (beforeImageKey != null && !beforeImageKey.isBlank()) {
            IssueAttachment beforeAttach = new IssueAttachment(
                    issue,
                    "/api/v1/media/download/" + beforeImageKey,
                    beforeImageKey,
                    "image/jpeg",
                    null,
                    AttachmentType.RESOLUTION_PROOF_BEFORE,
                    user
            );
            attachmentRepository.save(beforeAttach);
        }

        if (afterImageKey != null && !afterImageKey.isBlank()) {
            IssueAttachment afterAttach = new IssueAttachment(
                    issue,
                    "/api/v1/media/download/" + afterImageKey,
                    afterImageKey,
                    "image/jpeg",
                    null,
                    AttachmentType.RESOLUTION_PROOF_AFTER,
                    user
            );
            attachmentRepository.save(afterAttach);
        }
    }

    private void saveReopenProof(Issue issue, User user, String reopenImageKey) {
        if (reopenImageKey != null && !reopenImageKey.isBlank()) {
            IssueAttachment reopenAttach = new IssueAttachment(
                    issue,
                    "/api/v1/media/download/" + reopenImageKey,
                    reopenImageKey,
                    "image/jpeg",
                    null,
                    AttachmentType.REOPEN_EVIDENCE,
                    user
            );
            attachmentRepository.save(reopenAttach);
        }
    }

    private void dispatchStatusNotifications(Issue issue, IssueStatus from, IssueStatus to) {
        String msg = String.format("Issue '%s' transitioned from %s to %s.", issue.getTitle(), from, to);

        if (to == IssueStatus.RESOLVED) {
            notificationService.sendNotification(
                    issue.getResident(),
                    issue,
                    "Issue Resolved - Verification Needed",
                    "Your reported issue '" + issue.getTitle() + "' was marked resolved. Please review the before/after photos and confirm or dispute.",
                    NotificationType.RESOLUTION_VERIFY
            );
        } else if (to == IssueStatus.REOPENED) {
            if (issue.getAssignedStaff() != null) {
                notificationService.sendNotification(
                        issue.getAssignedStaff(),
                        issue,
                        "Issue Reopened by Citizen",
                        "Resident disputed resolution for issue '" + issue.getTitle() + "'. Priority raised to HIGH.",
                        NotificationType.STATUS_CHANGE
                );
            }
        } else {
            notificationService.sendNotification(
                    issue.getResident(),
                    issue,
                    "Status Update: " + to,
                    msg,
                    NotificationType.STATUS_CHANGE
            );
        }
    }
}

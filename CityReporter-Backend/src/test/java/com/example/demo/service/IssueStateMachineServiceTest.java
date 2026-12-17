package com.example.demo.service;

import com.example.demo.exception.BadRequestException;
import com.example.demo.exception.ForbiddenException;
import com.example.demo.exception.InvalidStateTransitionException;
import com.example.demo.model.*;
import com.example.demo.repository.IssueAttachmentRepository;
import com.example.demo.repository.IssueRepository;
import com.example.demo.repository.IssueStatusHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class IssueStateMachineServiceTest {

    @Mock
    private IssueRepository issueRepository;

    @Mock
    private IssueStatusHistoryRepository statusHistoryRepository;

    @Mock
    private IssueAttachmentRepository attachmentRepository;

    @Mock
    private NotificationService notificationService;

    private IssueStateMachineService stateMachineService;

    private User resident;
    private User staff;
    private User admin;
    private Issue issue;

    @BeforeEach
    void setUp() {
        stateMachineService = new IssueStateMachineService(
                issueRepository,
                statusHistoryRepository,
                attachmentRepository,
                notificationService,
                7
        );

        resident = new User("res@example.com", "pass", "Resident User", "123", Role.ROLE_RESIDENT);
        resident.setId(1L);

        staff = new User("staff@example.com", "pass", "Staff Member", "456", Role.ROLE_STAFF);
        staff.setId(2L);

        admin = new User("admin@example.com", "pass", "Admin User", "789", Role.ROLE_ADMIN);
        admin.setId(3L);

        issue = new Issue();
        issue.setId(10L);
        issue.setTrackingNumber("ISS-2026-00001");
        issue.setTitle("Pothole");
        issue.setDescription("Deep hole");
        issue.setStatus(IssueStatus.IN_PROGRESS);
        issue.setResident(resident);
        issue.setAssignedStaff(staff);
    }

    @Test
    void testInvalidTransitionThrowsException() {
        issue.setStatus(IssueStatus.REPORTED);

        // Cannot jump directly from REPORTED to RESOLVED
        assertThrows(InvalidStateTransitionException.class, () ->
                stateMachineService.transitionStatus(
                        issue,
                        IssueStatus.RESOLVED,
                        admin,
                        "Reason",
                        "Notes",
                        "before.jpg",
                        "after.jpg"
                )
        );
    }

    @Test
    void testResolveFailsWithoutProofPhotos() {
        assertThrows(BadRequestException.class, () ->
                stateMachineService.transitionStatus(
                        issue,
                        IssueStatus.RESOLVED,
                        staff,
                        "Reason",
                        "Completed road fix",
                        null, // missing before image
                        "after.jpg"
                )
        );
    }

    @Test
    void testSuccessfulResolutionWithProofs() {
        when(issueRepository.save(any(Issue.class))).thenReturn(issue);

        Issue resolved = stateMachineService.transitionStatus(
                issue,
                IssueStatus.RESOLVED,
                staff,
                "Fixed road surface",
                "Applied hot asphalt and rolled flat",
                "before_photo.jpg",
                "after_photo.jpg"
        );

        assertEquals(IssueStatus.RESOLVED, resolved.getStatus());
        assertNotNull(resolved.getResolvedAt());
        verify(issueRepository, times(1)).save(issue);
        verify(statusHistoryRepository, times(1)).save(any(IssueStatusHistory.class));
        verify(attachmentRepository, times(2)).save(any(IssueAttachment.class));
    }

    @Test
    void testResidentCanReopenWithinGracePeriod() {
        issue.setStatus(IssueStatus.RESOLVED);
        issue.setResolvedAt(LocalDateTime.now().minusDays(2)); // within 7-day grace period
        when(issueRepository.save(any(Issue.class))).thenReturn(issue);

        Issue reopened = stateMachineService.transitionStatus(
                issue,
                IssueStatus.REOPENED,
                resident,
                "The asphalt washed away after rain",
                null,
                null,
                null
        );

        assertEquals(IssueStatus.REOPENED, reopened.getStatus());
        assertEquals(1, reopened.getReopenCount());
        assertEquals(Priority.HIGH, reopened.getPriority());
    }

    @Test
    void testReopenFailsAfterGracePeriodExpired() {
        issue.setStatus(IssueStatus.RESOLVED);
        issue.setResolvedAt(LocalDateTime.now().minusDays(10)); // 10 days ago (past 7-day grace period)

        assertThrows(BadRequestException.class, () ->
                stateMachineService.transitionStatus(
                        issue,
                        IssueStatus.REOPENED,
                        resident,
                        "Reopening too late",
                        null,
                        null,
                        null
                )
        );
    }

    @Test
    void testNonCreatorCannotConfirmOrDisputeResolution() {
        issue.setStatus(IssueStatus.RESOLVED);
        issue.setResolvedAt(LocalDateTime.now().minusDays(1));

        User otherResident = new User("other@example.com", "pass", "Other Resident", "999", Role.ROLE_RESIDENT);
        otherResident.setId(99L);

        // Admin cannot confirm resolution of someone else's issue
        assertThrows(ForbiddenException.class, () ->
                stateMachineService.transitionStatus(
                        issue, IssueStatus.CLOSED, admin, "Closing", null, null, null
                )
        );

        // Admin cannot dispute/reopen someone else's issue
        assertThrows(ForbiddenException.class, () ->
                stateMachineService.transitionStatus(
                        issue, IssueStatus.REOPENED, admin, "Disputing on behalf", null, null, null
                )
        );

        // Another resident cannot confirm or reopen
        assertThrows(ForbiddenException.class, () ->
                stateMachineService.transitionStatus(
                        issue, IssueStatus.CLOSED, otherResident, "Closing", null, null, null
                )
        );
        assertThrows(ForbiddenException.class, () ->
                stateMachineService.transitionStatus(
                        issue, IssueStatus.REOPENED, otherResident, "Disputing issue fix", null, null, null
                )
        );
    }

    @Test
    void testStaffCannotTransitionToAssigned() {
        issue.setStatus(IssueStatus.UNDER_REVIEW);
        assertThrows(ForbiddenException.class, () ->
                stateMachineService.transitionStatus(
                        issue, IssueStatus.ASSIGNED, staff, "Attempting unauthorized assign", null, null, null
                )
        );
    }

    @Test
    void testReopenPersistsReopenEvidenceAndClearsResolvedMetadata() {
        issue.setStatus(IssueStatus.RESOLVED);
        issue.setResolvedAt(LocalDateTime.now().minusDays(1));
        issue.setResolutionNotes("Old notes");
        when(issueRepository.save(any(Issue.class))).thenReturn(issue);

        Issue reopened = stateMachineService.transitionStatus(
                issue, IssueStatus.REOPENED, resident,
                "Water is still leaking near curb", null, null, "reopen-proof.jpg"
        );

        assertEquals(IssueStatus.REOPENED, reopened.getStatus());
        assertNull(reopened.getResolvedAt());
        assertNull(reopened.getResolutionNotes());
        verify(attachmentRepository, times(1)).save(argThat(att ->
                att.getAttachmentType() == AttachmentType.REOPEN_EVIDENCE
                        && "reopen-proof.jpg".equals(att.getFileKey())));
    }
}

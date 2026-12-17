package com.example.demo.service;

import com.example.demo.model.Issue;
import com.example.demo.model.IssueStatus;
import com.example.demo.model.IssueStatusHistory;
import com.example.demo.model.NotificationType;
import com.example.demo.repository.IssueRepository;
import com.example.demo.repository.IssueStatusHistoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

@Service
public class SlaService {

    private static final Logger logger = LoggerFactory.getLogger(SlaService.class);

    private final IssueRepository issueRepository;
    private final IssueStatusHistoryRepository statusHistoryRepository;
    private final NotificationService notificationService;
    private final int resolutionGracePeriodDays;

    public SlaService(
            IssueRepository issueRepository,
            IssueStatusHistoryRepository statusHistoryRepository,
            NotificationService notificationService,
            @Value("${app.issue.resolution-grace-period-days:7}") int resolutionGracePeriodDays) {
        this.issueRepository = issueRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.notificationService = notificationService;
        this.resolutionGracePeriodDays = resolutionGracePeriodDays;
    }

    /**
     * SLA Monitor: Evaluates active tickets against deadlines every 15 minutes.
     */
    @Scheduled(cron = "0 */15 * * * *")
    @Transactional
    public void monitorSlaBreaches() {
        logger.info("Running SLA monitor check...");

        List<IssueStatus> terminalStatuses = Arrays.asList(
                IssueStatus.RESOLVED,
                IssueStatus.CLOSED,
                IssueStatus.REJECTED
        );

        List<Issue> overdueIssues = issueRepository.findByStatusNotInAndSlaDeadlineBeforeAndIsOverdueFalse(
                terminalStatuses,
                LocalDateTime.now()
        );

        for (Issue issue : overdueIssues) {
            issue.setIsOverdue(true);
            issueRepository.save(issue);

            logger.warn("SLA Breach detected on issue: {}", issue.getTrackingNumber());

            // Alert Assigned Staff
            if (issue.getAssignedStaff() != null) {
                notificationService.sendNotification(
                        issue.getAssignedStaff(),
                        issue,
                        "SLA OVERDUE: " + issue.getTrackingNumber(),
                        "Issue '" + issue.getTitle() + "' has breached its SLA resolution deadline!",
                        NotificationType.SLA_WARNING
                );
            }
        }
    }

    /**
     * Auto-Closure: Auto-closes resolved issues if citizen has not verified within grace period.
     */
    @Scheduled(cron = "0 0 2 * * *")
    @Transactional
    public void autoCloseResolvedIssues() {
        logger.info("Running auto-closure check for unverified resolved issues...");

        LocalDateTime threshold = LocalDateTime.now().minusDays(resolutionGracePeriodDays);
        List<Issue> unverifiedIssues = issueRepository.findByStatusAndResolvedAtBefore(
                IssueStatus.RESOLVED,
                threshold
        );

        for (Issue issue : unverifiedIssues) {
            issue.setStatus(IssueStatus.CLOSED);
            issue.setClosedAt(LocalDateTime.now());
            issueRepository.save(issue);

            IssueStatusHistory history = new IssueStatusHistory(
                    issue,
                    IssueStatus.RESOLVED,
                    IssueStatus.CLOSED,
                    issue.getResident(),
                    "Auto-closed by system after " + resolutionGracePeriodDays + " days of inactivity."
            );
            statusHistoryRepository.save(history);

            notificationService.sendNotification(
                    issue.getResident(),
                    issue,
                    "Issue Closed: " + issue.getTrackingNumber(),
                    "Issue '" + issue.getTitle() + "' has been automatically closed.",
                    NotificationType.STATUS_CHANGE
            );
        }
    }
}

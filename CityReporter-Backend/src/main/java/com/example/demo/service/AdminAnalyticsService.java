package com.example.demo.service;

import com.example.demo.dto.response.DashboardAnalyticsDto;
import com.example.demo.model.Category;
import com.example.demo.model.Department;
import com.example.demo.model.Issue;
import com.example.demo.model.IssueStatus;
import com.example.demo.repository.CategoryRepository;
import com.example.demo.repository.DepartmentRepository;
import com.example.demo.repository.IssueRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class AdminAnalyticsService {

    private final IssueRepository issueRepository;
    private final DepartmentRepository departmentRepository;
    private final CategoryRepository categoryRepository;

    public AdminAnalyticsService(
            IssueRepository issueRepository,
            DepartmentRepository departmentRepository,
            CategoryRepository categoryRepository) {
        this.issueRepository = issueRepository;
        this.departmentRepository = departmentRepository;
        this.categoryRepository = categoryRepository;
    }

    @Transactional(readOnly = true)
    public DashboardAnalyticsDto getDashboardAnalytics() {
        return getDashboardAnalytics(null);
    }

    @Transactional(readOnly = true)
    public DashboardAnalyticsDto getDashboardAnalytics(String timeRange) {
        List<Issue> rawIssues = issueRepository.findAll();

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime startOfDay = now.toLocalDate().atStartOfDay();
        LocalDateTime startOfWeek = now.toLocalDate().minusDays(7).atStartOfDay();
        LocalDateTime startOfMonth = now.toLocalDate().minusDays(30).atStartOfDay();
        LocalDateTime startOfYear = now.withDayOfYear(1).toLocalDate().atStartOfDay();

        long globalToday = 0;
        long globalThisWeek = 0;
        long globalThisMonth = 0;
        long globalThisYear = 0;

        for (Issue issue : rawIssues) {
            if (issue.getCreatedAt() != null) {
                if (!issue.getCreatedAt().isBefore(startOfDay)) {
                    globalToday++;
                }
                if (!issue.getCreatedAt().isBefore(startOfWeek)) {
                    globalThisWeek++;
                }
                if (!issue.getCreatedAt().isBefore(startOfMonth)) {
                    globalThisMonth++;
                }
                if (!issue.getCreatedAt().isBefore(startOfYear)) {
                    globalThisYear++;
                }
            }
        }

        // Apply timeRange filter if specified
        List<Issue> filteredIssues;
        if (timeRange != null && !timeRange.isBlank() && !"all".equalsIgnoreCase(timeRange)) {
            filteredIssues = rawIssues.stream().filter(issue -> {
                if (issue.getCreatedAt() == null) return false;
                if ("today".equalsIgnoreCase(timeRange)) {
                    return !issue.getCreatedAt().isBefore(startOfDay);
                } else if ("week".equalsIgnoreCase(timeRange) || "this_week".equalsIgnoreCase(timeRange)) {
                    return !issue.getCreatedAt().isBefore(startOfWeek);
                } else if ("month".equalsIgnoreCase(timeRange) || "this_month".equalsIgnoreCase(timeRange)) {
                    return !issue.getCreatedAt().isBefore(startOfMonth);
                } else if ("year".equalsIgnoreCase(timeRange) || "this_year".equalsIgnoreCase(timeRange)) {
                    return !issue.getCreatedAt().isBefore(startOfYear);
                }
                return true;
            }).toList();
        } else {
            filteredIssues = rawIssues;
        }

        long total = filteredIssues.size();
        long active = 0;
        long resolved = 0;
        long closed = 0;
        long reopened = 0;
        long overdue = 0;
        long completedWithinSla = 0;
        long totalCompleted = 0;

        Map<String, Long> statusCounts = new HashMap<>();
        Map<String, Long> categoryCounts = new HashMap<>();

        for (Issue issue : filteredIssues) {
            IssueStatus status = issue.getStatus();
            statusCounts.put(status.name(), statusCounts.getOrDefault(status.name(), 0L) + 1);

            if (issue.getCategory() != null) {
                String catName = issue.getCategory().getName();
                categoryCounts.put(catName, categoryCounts.getOrDefault(catName, 0L) + 1);
            }

            if (issue.getIsOverdue()) {
                overdue++;
            }

            if (issue.getReopenCount() > 0) {
                reopened++;
            }

            if (status == IssueStatus.RESOLVED) {
                resolved++;
                totalCompleted++;
                if (issue.getResolvedAt() != null && issue.getSlaDeadline() != null && !issue.getResolvedAt().isAfter(issue.getSlaDeadline())) {
                    completedWithinSla++;
                }
            } else if (status == IssueStatus.CLOSED) {
                closed++;
                totalCompleted++;
                if (issue.getResolvedAt() != null && issue.getSlaDeadline() != null && !issue.getResolvedAt().isAfter(issue.getSlaDeadline())) {
                    completedWithinSla++;
                }
            } else if (status != IssueStatus.REJECTED) {
                active++;
            }
        }

        double slaRate = totalCompleted > 0
                ? Math.round((double) completedWithinSla / totalCompleted * 1000.0) / 10.0
                : 100.0;

        DashboardAnalyticsDto.SummaryStats summary = new DashboardAnalyticsDto.SummaryStats(
                total, active, resolved, closed, reopened, overdue, slaRate,
                globalToday, globalThisWeek, globalThisMonth, globalThisYear
        );

        // Department performance
        List<Department> departments = departmentRepository.findAll();
        List<DashboardAnalyticsDto.DepartmentPerformance> deptPerformances = new ArrayList<>();

        for (Department dept : departments) {
            long deptTotal = 0;
            long deptInProgress = 0;
            long deptResolved = 0;
            long deptOverdue = 0;
            long deptSlaOk = 0;
            long deptDone = 0;

            for (Issue issue : filteredIssues) {
                if (issue.getDepartment() != null && issue.getDepartment().getId().equals(dept.getId())) {
                    deptTotal++;
                    if (issue.getStatus() == IssueStatus.IN_PROGRESS) deptInProgress++;
                    if (issue.getStatus() == IssueStatus.RESOLVED || issue.getStatus() == IssueStatus.CLOSED) {
                        deptResolved++;
                        deptDone++;
                        if (issue.getResolvedAt() != null && issue.getSlaDeadline() != null && !issue.getResolvedAt().isAfter(issue.getSlaDeadline())) {
                            deptSlaOk++;
                        }
                    }
                    if (issue.getIsOverdue()) deptOverdue++;
                }
            }

            double deptSlaPercentage = deptDone > 0
                    ? Math.round((double) deptSlaOk / deptDone * 1000.0) / 10.0
                    : 100.0;

            deptPerformances.add(new DashboardAnalyticsDto.DepartmentPerformance(
                    dept.getId(),
                    dept.getName(),
                    deptTotal,
                    deptInProgress,
                    deptResolved,
                    deptOverdue,
                    deptSlaPercentage
            ));
        }

        List<DashboardAnalyticsDto.CategoryDistribution> catList = new ArrayList<>();
        categoryCounts.forEach((cat, cnt) -> catList.add(new DashboardAnalyticsDto.CategoryDistribution(cat, cnt)));

        List<DashboardAnalyticsDto.StatusCount> statusList = new ArrayList<>();
        statusCounts.forEach((st, cnt) -> statusList.add(new DashboardAnalyticsDto.StatusCount(st, cnt)));

        DashboardAnalyticsDto dto = new DashboardAnalyticsDto();
        dto.setSummary(summary);
        dto.setDepartmentPerformance(deptPerformances);
        dto.setCategoryDistribution(catList);
        dto.setStatusDistribution(statusList);

        return dto;
    }
}

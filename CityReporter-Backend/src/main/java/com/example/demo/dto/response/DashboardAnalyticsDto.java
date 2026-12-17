package com.example.demo.dto.response;

import java.util.ArrayList;
import java.util.List;

public class DashboardAnalyticsDto {

    private SummaryStats summary;
    private List<DepartmentPerformance> departmentPerformance = new ArrayList<>();
    private List<CategoryDistribution> categoryDistribution = new ArrayList<>();
    private List<StatusCount> statusDistribution = new ArrayList<>();

    public DashboardAnalyticsDto() {}

    public static class SummaryStats {
        private long totalIssues;
        private long activeIssues;
        private long resolvedIssues;
        private long closedIssues;
        private long reopenedIssues;
        private long overdueIssues;
        private double overallSlaComplianceRate;
        private long issuesToday;
        private long issuesThisWeek;
        private long issuesThisMonth;
        private long issuesThisYear;

        public SummaryStats() {}

        public SummaryStats(long totalIssues, long activeIssues, long resolvedIssues, long closedIssues, long reopenedIssues, long overdueIssues, double overallSlaComplianceRate) {
            this(totalIssues, activeIssues, resolvedIssues, closedIssues, reopenedIssues, overdueIssues, overallSlaComplianceRate, 0, 0, 0, 0);
        }

        public SummaryStats(long totalIssues, long activeIssues, long resolvedIssues, long closedIssues, long reopenedIssues, long overdueIssues, double overallSlaComplianceRate, long issuesToday, long issuesThisWeek, long issuesThisMonth) {
            this(totalIssues, activeIssues, resolvedIssues, closedIssues, reopenedIssues, overdueIssues, overallSlaComplianceRate, issuesToday, issuesThisWeek, issuesThisMonth, 0);
        }

        public SummaryStats(long totalIssues, long activeIssues, long resolvedIssues, long closedIssues, long reopenedIssues, long overdueIssues, double overallSlaComplianceRate, long issuesToday, long issuesThisWeek, long issuesThisMonth, long issuesThisYear) {
            this.totalIssues = totalIssues;
            this.activeIssues = activeIssues;
            this.resolvedIssues = resolvedIssues;
            this.closedIssues = closedIssues;
            this.reopenedIssues = reopenedIssues;
            this.overdueIssues = overdueIssues;
            this.overallSlaComplianceRate = overallSlaComplianceRate;
            this.issuesToday = issuesToday;
            this.issuesThisWeek = issuesThisWeek;
            this.issuesThisMonth = issuesThisMonth;
            this.issuesThisYear = issuesThisYear;
        }

        public long getTotalIssues() { return totalIssues; }
        public void setTotalIssues(long totalIssues) { this.totalIssues = totalIssues; }

        public long getActiveIssues() { return activeIssues; }
        public void setActiveIssues(long activeIssues) { this.activeIssues = activeIssues; }

        public long getResolvedIssues() { return resolvedIssues; }
        public void setResolvedIssues(long resolvedIssues) { this.resolvedIssues = resolvedIssues; }

        public long getClosedIssues() { return closedIssues; }
        public void setClosedIssues(long closedIssues) { this.closedIssues = closedIssues; }

        public long getReopenedIssues() { return reopenedIssues; }
        public void setReopenedIssues(long reopenedIssues) { this.reopenedIssues = reopenedIssues; }

        public long getOverdueIssues() { return overdueIssues; }
        public void setOverdueIssues(long overdueIssues) { this.overdueIssues = overdueIssues; }

        public double getOverallSlaComplianceRate() { return overallSlaComplianceRate; }
        public void setOverallSlaComplianceRate(double overallSlaComplianceRate) { this.overallSlaComplianceRate = overallSlaComplianceRate; }

        public long getIssuesToday() { return issuesToday; }
        public void setIssuesToday(long issuesToday) { this.issuesToday = issuesToday; }

        public long getIssuesThisWeek() { return issuesThisWeek; }
        public void setIssuesThisWeek(long issuesThisWeek) { this.issuesThisWeek = issuesThisWeek; }

        public long getIssuesThisMonth() { return issuesThisMonth; }
        public void setIssuesThisMonth(long issuesThisMonth) { this.issuesThisMonth = issuesThisMonth; }

        public long getIssuesThisYear() { return issuesThisYear; }
        public void setIssuesThisYear(long issuesThisYear) { this.issuesThisYear = issuesThisYear; }
    }

    public static class DepartmentPerformance {
        private Long departmentId;
        private String departmentName;
        private long totalAssigned;
        private long inProgress;
        private long resolved;
        private long overdue;
        private double slaCompliancePercentage;

        public DepartmentPerformance() {}

        public DepartmentPerformance(Long departmentId, String departmentName, long totalAssigned, long inProgress, long resolved, long overdue, double slaCompliancePercentage) {
            this.departmentId = departmentId;
            this.departmentName = departmentName;
            this.totalAssigned = totalAssigned;
            this.inProgress = inProgress;
            this.resolved = resolved;
            this.overdue = overdue;
            this.slaCompliancePercentage = slaCompliancePercentage;
        }

        public Long getDepartmentId() { return departmentId; }
        public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }

        public String getDepartmentName() { return departmentName; }
        public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }

        public long getTotalAssigned() { return totalAssigned; }
        public void setTotalAssigned(long totalAssigned) { this.totalAssigned = totalAssigned; }

        public long getInProgress() { return inProgress; }
        public void setInProgress(long inProgress) { this.inProgress = inProgress; }

        public long getResolved() { return resolved; }
        public void setResolved(long resolved) { this.resolved = resolved; }

        public long getOverdue() { return overdue; }
        public void setOverdue(long overdue) { this.overdue = overdue; }

        public double getSlaCompliancePercentage() { return slaCompliancePercentage; }
        public void setSlaCompliancePercentage(double slaCompliancePercentage) { this.slaCompliancePercentage = slaCompliancePercentage; }
    }

    public static class CategoryDistribution {
        private String categoryName;
        private long count;

        public CategoryDistribution() {}

        public CategoryDistribution(String categoryName, long count) {
            this.categoryName = categoryName;
            this.count = count;
        }

        public String getCategoryName() { return categoryName; }
        public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

        public long getCount() { return count; }
        public void setCount(long count) { this.count = count; }
    }

    public static class StatusCount {
        private String status;
        private long count;

        public StatusCount() {}

        public StatusCount(String status, long count) {
            this.status = status;
            this.count = count;
        }

        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }

        public long getCount() { return count; }
        public void setCount(long count) { this.count = count; }
    }

    public SummaryStats getSummary() { return summary; }
    public void setSummary(SummaryStats summary) { this.summary = summary; }

    public List<DepartmentPerformance> getDepartmentPerformance() { return departmentPerformance; }
    public void setDepartmentPerformance(List<DepartmentPerformance> departmentPerformance) { this.departmentPerformance = departmentPerformance; }

    public List<CategoryDistribution> getCategoryDistribution() { return categoryDistribution; }
    public void setCategoryDistribution(List<CategoryDistribution> categoryDistribution) { this.categoryDistribution = categoryDistribution; }

    public List<StatusCount> getStatusDistribution() { return statusDistribution; }
    public void setStatusDistribution(List<StatusCount> statusDistribution) { this.statusDistribution = statusDistribution; }
}

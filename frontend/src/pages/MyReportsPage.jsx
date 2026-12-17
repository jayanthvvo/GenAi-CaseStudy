import React, { useState, useEffect, useMemo } from 'react';
import { issueApi } from '../api/issueApi';
import { IssueCard } from '../components/IssueCard';
import { TimeframeFilterBar } from '../components/TimeframeFilterBar';
import {
  filterByTimeframe,
  groupItemsByTimeframe,
  getTimeframeCounts,
  TIMEFRAME_SECTIONS,
} from '../utils/dateGrouping';
import { Link } from 'react-router-dom';
import { AlertCircle, RefreshCw, Plus, CheckCircle2 } from 'lucide-react';

export const MyReportsPage = () => {
  const [issues, setIssues] = useState([]);
  const [loading, setLoading] = useState(true);
  const [timeframe, setTimeframe] = useState('week');
  const [sectionMode, setSectionMode] = useState('all'); // 'all' | 'overdue'
  const [isGroupedByTime, setIsGroupedByTime] = useState(true);

  const fetchMyIssues = async () => {
    try {
      setLoading(true);
      const data = await issueApi.getMyReports({ size: 100 });
      setIssues(data.content || []);
    } catch (err) {
      console.error('Failed to load my reports:', err);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchMyIssues();
  }, []);

  const timeframeCounts = useMemo(() => getTimeframeCounts(issues), [issues]);

  const timeframeIssues = useMemo(
    () => filterByTimeframe(issues, timeframe),
    [issues, timeframe]
  );

  const overdueInTimeframe = useMemo(
    () => timeframeIssues.filter((i) => i.isOverdue === true),
    [timeframeIssues]
  );

  const displayIssues = useMemo(() => {
    if (sectionMode === 'overdue') {
      return overdueInTimeframe;
    }
    return timeframeIssues;
  }, [sectionMode, overdueInTimeframe, timeframeIssues]);

  const groupedIssues = useMemo(
    () => groupItemsByTimeframe(displayIssues),
    [displayIssues]
  );

  const timeframeLabel =
    timeframe === 'today'
      ? 'Today'
      : timeframe === 'week'
      ? 'This Week'
      : timeframe === 'month'
      ? 'This Month'
      : timeframe === 'year'
      ? 'This Year'
      : 'All Time';

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-7 space-y-6">
      {/* Minimal Header */}
      <header className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 pb-5 border-b border-zinc-200/70 dark:border-white/[0.06]">
        <div>
          <h1 className="text-xl sm:text-2xl font-semibold tracking-tight text-zinc-950 dark:text-zinc-50">
            My Reports
          </h1>
          <p className="text-xs sm:text-sm text-zinc-500 dark:text-zinc-400 mt-1">
            Track civic complaints you submitted, monitor SLA timers, and review resolution progress.
          </p>
        </div>

        <div className="flex items-center gap-2 shrink-0">
          <button
            type="button"
            onClick={fetchMyIssues}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-white dark:bg-[#111215] hover:bg-zinc-50 dark:hover:bg-white/[0.05] border border-zinc-200/80 dark:border-white/[0.08] text-xs font-medium text-zinc-700 dark:text-zinc-300 transition-colors cursor-pointer"
          >
            <RefreshCw className="w-3.5 h-3.5 text-zinc-400" />
            <span>Refresh</span>
          </button>
          <Link
            to="/report-issue"
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-zinc-900 hover:bg-zinc-800 dark:bg-zinc-100 dark:hover:bg-white text-white dark:text-zinc-950 font-medium text-xs transition-colors cursor-pointer"
          >
            <Plus className="w-3.5 h-3.5" />
            <span>Report Issue</span>
          </Link>
        </div>
      </header>

      <TimeframeFilterBar
        activeTimeframe={timeframe}
        onChangeTimeframe={(t) => setTimeframe(t)}
        counts={timeframeCounts}
        showYear={true}
        allowGrouping={timeframe === 'all'}
        isGrouped={isGroupedByTime}
        onToggleGrouping={(g) => setIsGroupedByTime(g)}
        showOverdueToggle={true}
        isOverdueOnly={sectionMode === 'overdue'}
        onToggleOverdue={(isOverdue) => setSectionMode(isOverdue ? 'overdue' : 'all')}
        overdueCount={overdueInTimeframe.length}
      />

      {sectionMode === 'overdue' && (
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 px-3.5 py-2.5 rounded-xl bg-rose-500/[0.06] border border-rose-500/20 text-xs">
          <div className="flex items-center gap-2 text-rose-700 dark:text-rose-300">
            <span className="w-1.5 h-1.5 rounded-full bg-rose-500 shrink-0" />
            <span className="font-medium">
              Showing {overdueInTimeframe.length} overdue {overdueInTimeframe.length === 1 ? 'report' : 'reports'} in {timeframeLabel}
            </span>
          </div>
          <button
            type="button"
            onClick={() => setSectionMode('all')}
            className="text-xs font-medium text-rose-700 dark:text-rose-300 hover:underline self-start sm:self-auto cursor-pointer"
          >
            Show all ({timeframeIssues.length})
          </button>
        </div>
      )}

      {loading ? (
        <div className="py-20 flex flex-col items-center justify-center text-zinc-400">
          <RefreshCw className="w-5 h-5 animate-spin mb-2" />
          <p className="text-xs font-medium">Loading reports...</p>
        </div>
      ) : displayIssues.length === 0 ? (
        <div className="bg-white dark:bg-[#111215] rounded-xl border border-zinc-200/80 dark:border-white/[0.08] p-10 text-center max-w-md mx-auto">
          {sectionMode === 'overdue' ? (
            <>
              <CheckCircle2 className="w-7 h-7 text-zinc-400 dark:text-zinc-500 mx-auto mb-2.5" />
              <h3 className="text-sm font-semibold text-zinc-900 dark:text-zinc-100 mb-1">
                No overdue tickets
              </h3>
              <p className="text-xs text-zinc-500 dark:text-zinc-400 mb-5">
                All of your reports in {timeframeLabel} are within their SLA limits.
              </p>
              <button
                type="button"
                onClick={() => setSectionMode('all')}
                className="px-3.5 py-1.5 bg-zinc-900 hover:bg-zinc-800 dark:bg-zinc-100 dark:hover:bg-white text-white dark:text-zinc-950 text-xs font-medium rounded-lg transition-colors cursor-pointer"
              >
                View all reports
              </button>
            </>
          ) : (
            <>
              <AlertCircle className="w-7 h-7 text-zinc-400 dark:text-zinc-500 mx-auto mb-2.5" />
              <h3 className="text-sm font-semibold text-zinc-900 dark:text-zinc-100 mb-1">
                No reports in {timeframeLabel}
              </h3>
              <p className="text-xs text-zinc-500 dark:text-zinc-400 mb-5">
                You have not submitted any civic issues in this timeframe.
              </p>
              <div className="flex items-center justify-center gap-2.5">
                <button
                  type="button"
                  onClick={() => setTimeframe('all')}
                  className="px-3.5 py-1.5 border border-zinc-200/80 dark:border-white/[0.08] rounded-lg text-xs font-medium text-zinc-700 dark:text-zinc-300 hover:bg-zinc-100 dark:hover:bg-white/[0.05] transition-colors cursor-pointer"
                >
                  View all time
                </button>
                <Link
                  to="/report-issue"
                  className="inline-flex items-center gap-1.5 px-3.5 py-1.5 bg-zinc-900 hover:bg-zinc-800 dark:bg-zinc-100 dark:hover:bg-white text-white dark:text-zinc-950 text-xs font-medium rounded-lg transition-colors cursor-pointer"
                >
                  <Plus className="w-3.5 h-3.5" />
                  <span>Report Issue</span>
                </Link>
              </div>
            </>
          )}
        </div>
      ) : timeframe === 'all' && isGroupedByTime && sectionMode === 'all' ? (
        <div className="space-y-8">
          {TIMEFRAME_SECTIONS.map((sec) => {
            const groupList = groupedIssues[sec.key] || [];
            if (groupList.length === 0) return null;

            return (
              <section key={sec.key} className="space-y-3">
                <div className="flex items-center justify-between pb-2 border-b border-zinc-200/70 dark:border-white/[0.06]">
                  <div className="flex items-center gap-2">
                    <h4 className="text-xs font-semibold text-zinc-900 dark:text-zinc-100">
                      {sec.label}
                    </h4>
                    <span className="text-[11px] font-mono text-zinc-400 dark:text-zinc-500 tabular-nums">
                      {groupList.length}
                    </span>
                  </div>
                  <span className="text-[11px] text-zinc-400 dark:text-zinc-500 hidden sm:inline">
                    {sec.description}
                  </span>
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
                  {groupList.map((issue) => (
                    <IssueCard key={issue.id} issue={issue} />
                  ))}
                </div>
              </section>
            );
          })}
        </div>
      ) : (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {displayIssues.map((issue) => (
            <IssueCard key={issue.id} issue={issue} />
          ))}
        </div>
      )}
    </div>
  );
};

export default MyReportsPage;

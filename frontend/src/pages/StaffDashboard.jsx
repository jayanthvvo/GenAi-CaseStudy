import React, { useState, useEffect } from 'react';
import { staffApi } from '../api/staffApi';
import { useAuth } from '../context/AuthContext';
import { StatusBadge } from '../components/StatusBadge';
import { PriorityBadge } from '../components/PriorityBadge';
import { SlaTimerBadge } from '../components/SlaTimerBadge';
import { TimeframeFilterBar } from '../components/TimeframeFilterBar';
import { AdminDeleteIssueModal } from '../components/AdminDeleteIssueModal';
import { StaffStatusModal, getValidStaffNextStatuses } from '../components/StaffStatusModal';
import { groupItemsByTimeframe, filterByTimeframe, TIMEFRAME_SECTIONS } from '../utils/dateGrouping';
import {
  CheckCircle2,
  AlertTriangle,
  ArrowRight,
  X,
  RefreshCw,
  UserCheck,
  Search,
  Filter,
  Trash2,
} from 'lucide-react';
import { Link, useLocation } from 'react-router-dom';

export const StaffDashboard = ({ embedded = false, refreshTrigger = 0 }) => {
  const { user, isAdmin } = useAuth();
  const location = useLocation();
  const returnTo = `${location.pathname}${location.search}`;
  const [issues, setIssues] = useState([]);
  const [kpiIssues, setKpiIssues] = useState([]);
  const [loading, setLoading] = useState(true);
  const [selectedIssue, setSelectedIssue] = useState(null);
  const [scope, setScope] = useState('all'); // 'all' | 'me' | 'dept'
  const [timeframe, setTimeframe] = useState('all'); // 'all' | 'today' | 'week' | 'month' | 'year'
  const [isGroupedByTime, setIsGroupedByTime] = useState(true);
  const [isOverdueOnly, setIsOverdueOnly] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');
  const [actionSuccess, setActionSuccess] = useState(null);
  const [actionError, setActionError] = useState(null);
  const [deleteTargetIssue, setDeleteTargetIssue] = useState(null);

  const fetchAssignedIssues = async ({ silent = false } = {}) => {
    try {
      if (!silent) {
        setLoading(true);
      }
      setActionError(null);
      if (scope === 'all') {
        const data = await staffApi.getAssignedIssues({ scope: 'all', size: 50 });
        const list = data.content || [];
        setIssues(list);
        setKpiIssues(list);
      } else {
        const [scopedData, allData] = await Promise.all([
          staffApi.getAssignedIssues({ scope, size: 50 }),
          staffApi.getAssignedIssues({ scope: 'all', size: 50 }),
        ]);
        setIssues(scopedData.content || []);
        setKpiIssues(allData.content || []);
      }
    } catch (err) {
      console.error('Failed to load assigned queue:', err);
      setActionError('Failed to load work queue: ' + (err.response?.data?.message || err.message));
    } finally {
      if (!silent) {
        setLoading(false);
      }
    }
  };

  useEffect(() => {
    fetchAssignedIssues();
    const handleRemoteUpdate = () => fetchAssignedIssues({ silent: true });
    window.addEventListener('cityreporter:ticket-updated', handleRemoteUpdate);
    window.addEventListener('cityreporter:ticket-reassigned', handleRemoteUpdate);
    return () => {
      window.removeEventListener('cityreporter:ticket-updated', handleRemoteUpdate);
      window.removeEventListener('cityreporter:ticket-reassigned', handleRemoteUpdate);
    };
  }, [scope]);

  useEffect(() => {
    if (refreshTrigger > 0) {
      fetchAssignedIssues();
    }
  }, [refreshTrigger]);

  const handleClaimTicket = async (issueId, trackingNumber) => {
    try {
      setActionError(null);
      setActionSuccess(null);
      await staffApi.claimIssue(issueId);
      setActionSuccess(`Claimed ticket ${trackingNumber}. You are now assigned as the primary technician.`);
      await fetchAssignedIssues();
    } catch (err) {
      setActionError('Could not claim ticket: ' + (err.response?.data?.message || err.message));
    }
  };

  const openUpdateModal = (issue) => {
    const validOptions = getValidStaffNextStatuses(issue.status);
    if (validOptions.length === 0) return;
    setSelectedIssue(issue);
  };

  const kpiSource = kpiIssues.length > 0 || scope === 'all' ? kpiIssues : issues;
  const assignedToMeCount = kpiSource.filter((i) => i.assignedStaffId && i.assignedStaffId === user?.id).length;
  const deptPoolCount = kpiSource.filter((i) => !i.assignedStaffId && !['RESOLVED', 'CLOSED', 'REJECTED'].includes(i.status)).length;
  const overdueCount = kpiSource.filter((i) => i.isOverdue === true).length;

  const timeframeCounts = {
    all: issues.length,
    today: issues.filter((i) => {
      const d = new Date(i.createdAt);
      const now = new Date();
      return !isNaN(d.getTime()) && d >= new Date(now.getFullYear(), now.getMonth(), now.getDate());
    }).length,
    week: issues.filter((i) => {
      const d = new Date(i.createdAt);
      const now = new Date();
      const day = now.getDay();
      const diff = day === 0 ? 6 : day - 1;
      const startOfWeek = new Date(now.getFullYear(), now.getMonth(), now.getDate() - diff);
      return !isNaN(d.getTime()) && d >= startOfWeek;
    }).length,
    month: issues.filter((i) => {
      const d = new Date(i.createdAt);
      const now = new Date();
      return !isNaN(d.getTime()) && d >= new Date(now.getFullYear(), now.getMonth(), 1);
    }).length,
    year: issues.filter((i) => {
      const d = new Date(i.createdAt);
      const now = new Date();
      return !isNaN(d.getTime()) && d >= new Date(now.getFullYear(), 0, 1);
    }).length,
    overdue: overdueCount,
  };

  const timeframeFiltered = filterByTimeframe(issues, timeframe);
  const overdueFiltered = isOverdueOnly
    ? timeframeFiltered.filter((i) => i.isOverdue === true)
    : timeframeFiltered;

  const filteredIssues = overdueFiltered.filter((item) => {
    if (!searchQuery.trim()) return true;
    const q = searchQuery.toLowerCase().trim();
    return (
      (item.trackingNumber && item.trackingNumber.toLowerCase().includes(q)) ||
      (item.title && item.title.toLowerCase().includes(q)) ||
      (item.addressText && item.addressText.toLowerCase().includes(q)) ||
      (item.categoryName && item.categoryName.toLowerCase().includes(q)) ||
      (item.departmentName && item.departmentName.toLowerCase().includes(q)) ||
      (item.assignedStaffName && item.assignedStaffName.toLowerCase().includes(q))
    );
  });

  const groupedIssues = groupItemsByTimeframe(filteredIssues);

  const renderTaskRow = (item) => {
    const isAssignedToMe = item.assignedStaffId && item.assignedStaffId === user?.id;
    const isUnassigned = !item.assignedStaffId;
    const isTerminalStatus = ['RESOLVED', 'CLOSED', 'REJECTED'].includes(item.status);
    const canStaffUpdate = isAssignedToMe && !isTerminalStatus && getValidStaffNextStatuses(item.status).length > 0;

    return (
      <tr key={item.id} className="hover:bg-zinc-50/60 dark:hover:bg-white/[0.02] transition-colors">
        <td className="py-3.5 px-4 font-mono text-[11px] text-zinc-500 dark:text-zinc-400">
          <Link
            to={`/issues/${item.id}`}
            state={{ from: returnTo }}
            className="hover:text-zinc-900 dark:hover:text-zinc-100 hover:underline"
          >
            {item.trackingNumber}
          </Link>
        </td>

        <td className="py-3.5 px-4 max-w-xs">
          <Link
            to={`/issues/${item.id}`}
            state={{ from: returnTo }}
            className="font-medium text-zinc-900 dark:text-zinc-100 hover:text-zinc-600 dark:hover:text-zinc-300 block truncate"
          >
            {item.title}
          </Link>
          <span className="text-[11px] text-zinc-400 dark:text-zinc-500 block truncate">
            {item.addressText || item.categoryName}
          </span>
        </td>

        <td className="py-3.5 px-4">
          <span className="block font-medium text-zinc-800 dark:text-zinc-200">
            {item.departmentName || 'Unassigned Dept'}
          </span>
          {isUnassigned ? (
            <span className="inline-block text-[11px] text-amber-700 dark:text-amber-400 mt-0.5">
              Claimable pool
            </span>
          ) : isAssignedToMe ? (
            <span className="inline-block text-[11px] text-zinc-600 dark:text-zinc-300 mt-0.5">
              Assigned to you
            </span>
          ) : (
            <span className="inline-block text-[11px] text-zinc-400 dark:text-zinc-500 mt-0.5">
              {item.assignedStaffName}
            </span>
          )}
        </td>

        <td className="py-3.5 px-4">
          <PriorityBadge priority={item.priority} />
        </td>

        <td className="py-3.5 px-4">
          <StatusBadge status={item.status} />
        </td>

        <td className="py-3.5 px-4">
          <SlaTimerBadge
            isOverdue={item.isOverdue}
            slaDeadline={item.slaDeadline}
            status={item.status}
          />
        </td>

        <td className="py-3.5 px-4 text-right space-x-2 whitespace-nowrap">
          {isAdmin || isTerminalStatus ? (
            <div className="inline-flex items-center gap-1.5">
              <Link
                to={`/issues/${item.id}`}
                state={{ from: returnTo }}
                className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg border border-zinc-200/80 dark:border-white/[0.08] bg-white dark:bg-white/[0.03] hover:bg-zinc-50 dark:hover:bg-white/[0.07] text-zinc-700 dark:text-zinc-300 font-medium text-xs transition-colors"
              >
                <span>Details</span>
                <ArrowRight className="w-3 h-3" />
              </Link>
              {isAdmin && (
                <button
                  type="button"
                  onClick={() => setDeleteTargetIssue(item)}
                  title="Permanently Delete Issue"
                  aria-label="Delete Issue"
                  className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg border border-rose-500/25 bg-rose-500/[0.06] hover:bg-rose-500/15 text-rose-600 dark:text-rose-400 font-medium text-xs transition-colors cursor-pointer"
                >
                  <Trash2 className="w-3 h-3" />
                  <span>Delete</span>
                </button>
              )}
            </div>
          ) : (
            <>
              {isUnassigned && user?.role === 'ROLE_STAFF' && !isTerminalStatus && (
                <button
                  type="button"
                  onClick={() => handleClaimTicket(item.id, item.trackingNumber)}
                  className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg border border-zinc-200/80 dark:border-white/[0.08] bg-white dark:bg-white/[0.04] hover:bg-zinc-50 dark:hover:bg-white/[0.08] text-zinc-800 dark:text-zinc-200 font-medium text-xs transition-colors cursor-pointer"
                >
                  <UserCheck className="w-3.5 h-3.5" />
                  <span>Claim</span>
                </button>
              )}
              {canStaffUpdate ? (
                <button
                  type="button"
                  onClick={() => openUpdateModal(item)}
                  className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg bg-zinc-900 hover:bg-zinc-800 dark:bg-zinc-100 dark:hover:bg-white text-white dark:text-zinc-950 font-medium text-xs transition-colors cursor-pointer"
                >
                  <span>Update</span>
                </button>
              ) : !isUnassigned ? (
                <span className="text-[11px] text-zinc-400 dark:text-zinc-500 px-2 py-1">
                  {item.assignedStaffName}
                </span>
              ) : null}
            </>
          )}
        </td>
      </tr>
    );
  };

  return (
    <div className={embedded ? 'space-y-6' : 'max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-7 space-y-6'}>
      {/* Minimal Header (hidden when embedded inside AdminDashboard) */}
      {!embedded && (
        <header className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 pb-5 border-b border-zinc-200/70 dark:border-white/[0.06]">
          <div>
            <h1 className="text-xl sm:text-2xl font-semibold tracking-tight text-zinc-950 dark:text-zinc-50">
              {isAdmin ? 'Citywide Work Queue' : 'Field Work Queue'}
            </h1>
            <p className="text-xs sm:text-sm text-zinc-500 dark:text-zinc-400 mt-1">
              {isAdmin
                ? `${user?.fullName || 'Administrator'} · Active municipal work orders across departments.`
                : `${user?.fullName || user?.username || 'Field Staff'} · ${user?.departmentName || 'Department Queue'}`}
            </p>
          </div>

          <button
            type="button"
            onClick={fetchAssignedIssues}
            disabled={loading}
            className="self-start sm:self-auto inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-white dark:bg-[#111215] hover:bg-zinc-50 dark:hover:bg-white/[0.05] border border-zinc-200/80 dark:border-white/[0.08] text-xs font-medium text-zinc-700 dark:text-zinc-300 transition-colors cursor-pointer disabled:opacity-50"
          >
            <RefreshCw className={`w-3.5 h-3.5 text-zinc-400 ${loading ? 'animate-spin' : ''}`} />
            <span>Refresh</span>
          </button>
        </header>
      )}

      {/* 4 Minimal Interactive KPI Filter Cards */}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-3.5">
        <button
          type="button"
          onClick={() => {
            setScope('all');
            setIsOverdueOnly(false);
          }}
          className={`p-4 rounded-xl border text-left transition-colors cursor-pointer ${
            scope === 'all' && !isOverdueOnly
              ? 'bg-zinc-50 dark:bg-white/[0.05] border-zinc-900 dark:border-white/[0.3]'
              : 'bg-white dark:bg-[#111215] border-zinc-200/80 dark:border-white/[0.08] hover:border-zinc-300 dark:hover:border-white/[0.16]'
          }`}
        >
          <div className="text-xs font-medium text-zinc-500 dark:text-zinc-400">All Tasks</div>
          <div className="text-2xl font-semibold tracking-tight text-zinc-950 dark:text-zinc-50 mt-2 tabular-nums">
            {kpiSource.length}
          </div>
        </button>

        <button
          type="button"
          onClick={() => {
            setScope('me');
            setIsOverdueOnly(false);
          }}
          className={`p-4 rounded-xl border text-left transition-colors cursor-pointer ${
            scope === 'me' && !isOverdueOnly
              ? 'bg-zinc-50 dark:bg-white/[0.05] border-zinc-900 dark:border-white/[0.3]'
              : 'bg-white dark:bg-[#111215] border-zinc-200/80 dark:border-white/[0.08] hover:border-zinc-300 dark:hover:border-white/[0.16]'
          }`}
        >
          <div className="text-xs font-medium text-zinc-500 dark:text-zinc-400">Assigned to You</div>
          <div className="text-2xl font-semibold tracking-tight text-zinc-950 dark:text-zinc-50 mt-2 tabular-nums">
            {assignedToMeCount}
          </div>
        </button>

        <button
          type="button"
          onClick={() => {
            setScope('dept');
            setIsOverdueOnly(false);
          }}
          className={`p-4 rounded-xl border text-left transition-colors cursor-pointer ${
            scope === 'dept' && !isOverdueOnly
              ? 'bg-zinc-50 dark:bg-white/[0.05] border-zinc-900 dark:border-white/[0.3]'
              : 'bg-white dark:bg-[#111215] border-zinc-200/80 dark:border-white/[0.08] hover:border-zinc-300 dark:hover:border-white/[0.16]'
          }`}
        >
          <div className="text-xs font-medium text-zinc-500 dark:text-zinc-400">Claimable Pool</div>
          <div className="text-2xl font-semibold tracking-tight text-zinc-950 dark:text-zinc-50 mt-2 tabular-nums">
            {deptPoolCount}
          </div>
        </button>

        <button
          type="button"
          onClick={() => setIsOverdueOnly(!isOverdueOnly)}
          className={`p-4 rounded-xl border text-left transition-colors cursor-pointer ${
            isOverdueOnly
              ? 'bg-rose-500/[0.06] border-rose-500/40'
              : 'bg-white dark:bg-[#111215] border-zinc-200/80 dark:border-white/[0.08] hover:border-zinc-300 dark:hover:border-white/[0.16]'
          }`}
        >
          <div className="flex items-center justify-between text-xs font-medium text-zinc-500 dark:text-zinc-400">
            <span>Overdue SLA</span>
            <span
              className={`w-1.5 h-1.5 rounded-full ${
                overdueCount > 0 ? 'bg-rose-500' : 'bg-zinc-400'
              }`}
            />
          </div>
          <div
            className={`text-2xl font-semibold tracking-tight mt-2 tabular-nums ${
              overdueCount > 0
                ? 'text-rose-600 dark:text-rose-400'
                : 'text-zinc-950 dark:text-zinc-50'
            }`}
          >
            {overdueCount}
          </div>
        </button>
      </div>

      {/* Inline Notifications */}
      {actionSuccess && (
        <div className="px-4 py-3 rounded-xl bg-emerald-500/[0.07] border border-emerald-500/20 text-xs text-emerald-700 dark:text-emerald-300 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <CheckCircle2 className="w-4 h-4 shrink-0" />
            <span>{actionSuccess}</span>
          </div>
          <button
            type="button"
            onClick={() => setActionSuccess(null)}
            className="text-emerald-600 hover:text-emerald-800 dark:hover:text-emerald-200 cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        </div>
      )}

      {actionError && (
        <div className="px-4 py-3 rounded-xl bg-rose-500/[0.07] border border-rose-500/20 text-xs text-rose-700 dark:text-rose-300 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <AlertTriangle className="w-4 h-4 shrink-0" />
            <span>{actionError}</span>
          </div>
          <button
            type="button"
            onClick={() => setActionError(null)}
            className="text-rose-600 hover:text-rose-800 dark:hover:text-rose-200 cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        </div>
      )}

      {/* Controls Bar */}
      <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-3">
        {!isAdmin ? (
          <div className="inline-flex p-0.5 bg-zinc-100/80 dark:bg-white/[0.04] border border-zinc-200/70 dark:border-white/[0.06] rounded-lg gap-0.5 self-start">
            <button
              type="button"
              onClick={() => setScope('all')}
              className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-md text-xs font-medium transition-colors cursor-pointer ${
                scope === 'all'
                  ? 'bg-white dark:bg-white/[0.1] text-zinc-950 dark:text-white shadow-2xs'
                  : 'text-zinc-600 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-200'
              }`}
            >
              <span>All Queue</span>
              <span className="text-[11px] tabular-nums text-zinc-400">{issues.length}</span>
            </button>

            <button
              type="button"
              onClick={() => setScope('me')}
              className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-md text-xs font-medium transition-colors cursor-pointer ${
                scope === 'me'
                  ? 'bg-white dark:bg-white/[0.1] text-zinc-950 dark:text-white shadow-2xs'
                  : 'text-zinc-600 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-200'
              }`}
            >
              <span>Assigned to Me</span>
              <span className="text-[11px] tabular-nums text-zinc-400">{assignedToMeCount}</span>
            </button>

            <button
              type="button"
              onClick={() => setScope('dept')}
              className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-md text-xs font-medium transition-colors cursor-pointer ${
                scope === 'dept'
                  ? 'bg-white dark:bg-white/[0.1] text-zinc-950 dark:text-white shadow-2xs'
                  : 'text-zinc-600 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-200'
              }`}
            >
              <span>Department Pool</span>
              <span className="text-[11px] tabular-nums text-zinc-400">{deptPoolCount}</span>
            </button>
          </div>
        ) : (
          <div />
        )}

        <div className="flex flex-wrap items-center gap-2">
          <div className="relative min-w-[190px] sm:min-w-[220px]">
            <Search className="w-3.5 h-3.5 text-zinc-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
            <input
              type="text"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder="Search work orders..."
              className="w-full pl-8 pr-7 py-1.5 text-xs bg-white dark:bg-[#111215] border border-zinc-200/80 dark:border-white/[0.08] rounded-lg text-zinc-900 dark:text-zinc-100 placeholder-zinc-400 focus:outline-none focus:border-zinc-400 dark:focus:border-white/[0.2]"
            />
            {searchQuery && (
              <button
                type="button"
                onClick={() => setSearchQuery('')}
                className="absolute right-2 top-1/2 -translate-y-1/2 text-zinc-400 hover:text-zinc-700 dark:hover:text-zinc-200 cursor-pointer"
              >
                <X className="w-3.5 h-3.5" />
              </button>
            )}
          </div>

          <TimeframeFilterBar
            variant="dropdown"
            activeTimeframe={timeframe}
            onChangeTimeframe={(t) => setTimeframe(t)}
            counts={timeframeCounts}
            showYear={true}
            allowGrouping={true}
            isGrouped={isGroupedByTime}
            onToggleGrouping={(g) => setIsGroupedByTime(g)}
            showOverdueToggle={true}
            isOverdueOnly={isOverdueOnly}
            onToggleOverdue={(val) => setIsOverdueOnly(val)}
            overdueCount={overdueCount}
          />
        </div>
      </div>

      {/* Work Queue Table */}
      {loading ? (
        <div className="py-20 flex flex-col items-center justify-center text-zinc-400">
          <RefreshCw className="w-5 h-5 animate-spin mb-2" />
          <p className="text-xs font-medium">Loading work orders...</p>
        </div>
      ) : issues.length === 0 ? (
        <div className="bg-white dark:bg-[#111215] rounded-xl border border-zinc-200/80 dark:border-white/[0.08] p-10 text-center max-w-md mx-auto">
          <CheckCircle2 className="w-7 h-7 text-zinc-400 dark:text-zinc-500 mx-auto mb-2.5" />
          <h3 className="text-sm font-semibold text-zinc-900 dark:text-zinc-100 mb-1">
            {scope === 'me'
              ? 'No tickets assigned to you'
              : scope === 'dept'
              ? 'No unassigned tickets in department pool'
              : 'Work queue is empty'}
          </h3>
          <p className="text-xs text-zinc-500 dark:text-zinc-400">
            {scope === 'me'
              ? 'Check the Department Pool tab to claim open issues.'
              : 'No tickets match the current queue view.'}
          </p>
        </div>
      ) : (
        <div className="bg-white dark:bg-[#111215] rounded-xl border border-zinc-200/80 dark:border-white/[0.08] overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse text-xs">
              <thead>
                <tr className="bg-zinc-50/70 dark:bg-white/[0.02] border-b border-zinc-200/70 dark:border-white/[0.06] text-zinc-500 dark:text-zinc-400 font-medium text-[11px]">
                  <th className="py-3 px-4">Tracking #</th>
                  <th className="py-3 px-4">Issue</th>
                  <th className="py-3 px-4">Department &amp; Staff</th>
                  <th className="py-3 px-4">Priority</th>
                  <th className="py-3 px-4">Status</th>
                  <th className="py-3 px-4">SLA</th>
                  <th className="py-3 px-4 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-zinc-100 dark:divide-white/[0.05]">
                {isGroupedByTime && timeframe === 'all' && !isOverdueOnly && !searchQuery.trim() ? (
                  TIMEFRAME_SECTIONS.map((sec) => {
                    const groupList = groupedIssues[sec.key] || [];
                    if (groupList.length === 0) return null;

                    return (
                      <React.Fragment key={sec.key}>
                        <tr className="bg-zinc-50/90 dark:bg-white/[0.03] border-y border-zinc-200/70 dark:border-white/[0.06]">
                          <td colSpan={7} className="py-2 px-4">
                            <div className="flex items-center justify-between">
                              <div className="flex items-center gap-2">
                                <span className="font-semibold text-xs text-zinc-800 dark:text-zinc-200">
                                  {sec.label}
                                </span>
                                <span className="text-[11px] font-mono text-zinc-400 tabular-nums">
                                  {groupList.length}
                                </span>
                              </div>
                              <span className="text-[11px] text-zinc-400 dark:text-zinc-500 hidden sm:inline">
                                {sec.description}
                              </span>
                            </div>
                          </td>
                        </tr>
                        {groupList.map((item) => renderTaskRow(item))}
                      </React.Fragment>
                    );
                  })
                ) : filteredIssues.length === 0 ? (
                  <tr>
                    <td colSpan={7} className="py-12 text-center text-xs text-zinc-400">
                      <div className="flex flex-col items-center justify-center gap-1.5">
                        <Filter className="w-5 h-5 text-zinc-400/80 mb-1" />
                        <p className="font-medium text-zinc-700 dark:text-zinc-300">
                          No work orders match the current filters.
                        </p>
                        <p className="text-[11px] text-zinc-500">
                          Try switching timeframe to All Time, clearing search keywords, or turning off Overdue.
                        </p>
                      </div>
                    </td>
                  </tr>
                ) : (
                  filteredIssues.map((item) => renderTaskRow(item))
                )}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* Status Update Modal */}
      <StaffStatusModal
        issue={selectedIssue}
        onClose={() => setSelectedIssue(null)}
        onUpdated={async (updatedIssue) => {
          setActionSuccess(`Issue ${updatedIssue.trackingNumber} updated to ${updatedIssue.status}.`);
          await fetchAssignedIssues();
        }}
      />

      {/* Admin Hard Delete Confirmation */}
      <AdminDeleteIssueModal
        issue={deleteTargetIssue}
        onClose={() => setDeleteTargetIssue(null)}
        onDeleted={(res) => {
          setIssues((prev) => prev.filter((i) => i.id !== res.issueId));
          setKpiIssues((prev) => prev.filter((i) => i.id !== res.issueId));
        }}
      />
    </div>
  );
};

export default StaffDashboard;

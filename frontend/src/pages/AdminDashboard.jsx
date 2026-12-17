import React, { useState, useEffect, useRef } from 'react';
import { adminApi } from '../api/adminApi';
import { issueApi } from '../api/issueApi';
import { workflowApi } from '../api/workflowApi';
import { StatusBadge } from '../components/StatusBadge';
import { PriorityBadge } from '../components/PriorityBadge';
import { TimeframeFilterBar } from '../components/TimeframeFilterBar';
import { AdminDeleteIssueModal } from '../components/AdminDeleteIssueModal';
import { groupItemsByTimeframe, TIMEFRAME_SECTIONS } from '../utils/dateGrouping';
import { Link, useSearchParams, useLocation } from 'react-router-dom';
import {
  RefreshCw,
  UserCheck,
  UserPlus,
  Search,
  CheckCircle2,
  MapPin,
  Clock,
  ChevronDown,
  X,
  Trash2,
} from 'lucide-react';

const VALID_ADMIN_TABS = new Set(['analytics', 'triage', 'departments', 'users']);

const ADMIN_TAB_META = {
  analytics: {
    title: 'Operations & Analytics',
    subtitle: 'Citywide SLA performance, complaint triage, and municipal department management.',
  },
  triage: {
    title: 'Operations & Analytics',
    subtitle: 'Inspect incoming issues and route work orders to municipal field crews.',
  },
  departments: {
    title: 'Operations & Analytics',
    subtitle: 'Manage municipal departments, SLA defaults, and complaint categories.',
  },
  users: {
    title: 'Operations & Analytics',
    subtitle: 'Manage municipal field personnel, department assignments, and administrators.',
  },
};

export const AdminDashboard = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const location = useLocation();
  const tabParam = searchParams.get('tab');
  const activeTab = VALID_ADMIN_TABS.has(tabParam) ? tabParam : 'analytics';
  const setActiveTab = (tabId) => {
    setSearchParams({ tab: tabId });
  };
  const [analytics, setAnalytics] = useState(null);
  const [unassignedIssues, setUnassignedIssues] = useState([]);
  const [unassignedCount, setUnassignedCount] = useState(0);
  const [departments, setDepartments] = useState([]);
  const [categories, setCategories] = useState([]);
  const [users, setUsers] = useState([]);
  const [loading, setLoading] = useState(true);

  const [analyticsTimeframe, setAnalyticsTimeframe] = useState('all'); // 'all' | 'today' | 'week' | 'month'
  const [analyticsLoading, setAnalyticsLoading] = useState(false);

  const [triageFilter, setTriageFilter] = useState('unassigned'); // 'unassigned' | 'assigned' | 'all'
  const [triageStatus, setTriageStatus] = useState('ALL');
  const [triageDeptId, setTriageDeptId] = useState('ALL');
  const [triageSearch, setTriageSearch] = useState('');
  const [triageTimeframe, setTriageTimeframe] = useState('all'); // 'all' | 'today' | 'week' | 'month'
  const [isGroupedByTime, setIsGroupedByTime] = useState(true);
  const [triageLoading, setTriageLoading] = useState(false);

  const triageFiltersRef = useRef({
    filterScope: 'unassigned',
    status: 'ALL',
    deptId: 'ALL',
    query: '',
    timeRange: 'all',
  });
  triageFiltersRef.current = {
    filterScope: triageFilter,
    status: triageStatus,
    deptId: triageDeptId,
    query: triageSearch,
    timeRange: triageTimeframe,
  };

  // Assignment Modal State
  const [assignIssue, setAssignIssue] = useState(null);
  const [selectedDeptId, setSelectedDeptId] = useState('');
  const [selectedStaffId, setSelectedStaffId] = useState('');
  const [assignNotes, setAssignNotes] = useState('');
  const [deptStaffList, setDeptStaffList] = useState([]);
  const [showAllStaff, setShowAllStaff] = useState(false);
  const [assigning, setAssigning] = useState(false);
  const [deleteTargetIssue, setDeleteTargetIssue] = useState(null);

  // Create Dept / Cat / Staff Form State
  const [newDept, setNewDept] = useState({ name: '', code: '', contactEmail: '', defaultSlaHours: 48 });
  const [newCat, setNewCat] = useState({
    name: '',
    code: '',
    departmentId: '',
    defaultPriority: 'MEDIUM',
    slaHours: 48,
  });
  const [showAddStaffModal, setShowAddStaffModal] = useState(false);
  const [selectedUserIdToAdd, setSelectedUserIdToAdd] = useState('');
  const [selectedDeptIdForStaff, setSelectedDeptIdForStaff] = useState('');
  const [addingStaff, setAddingStaff] = useState(false);
  const [staffSearchQuery, setStaffSearchQuery] = useState('');
  const [staffDeptFilter, setStaffDeptFilter] = useState('');
  const [userSearchQuery, setUserSearchQuery] = useState('');

  const fetchTriageIssues = async (
    filterScope = triageFilter,
    status = triageStatus,
    deptId = triageDeptId,
    query = triageSearch,
    timeRange = triageTimeframe
  ) => {
    try {
      setTriageLoading(true);
      const params = { size: 50 };
      if (filterScope === 'unassigned') {
        params.unassigned = true;
      } else if (filterScope === 'assigned') {
        params.unassigned = false;
      }
      if (status !== 'ALL') {
        params.status = status;
      }
      if (deptId !== 'ALL') {
        params.departmentId = Number(deptId);
      }
      if (query && query.trim()) {
        params.query = query.trim();
      }
      if (timeRange && timeRange !== 'all') {
        params.timeRange = timeRange;
      }

      const issuesData = await issueApi.searchIssues(params);
      setUnassignedIssues(issuesData.content || []);
    } catch (err) {
      console.error('Failed to load triage issues:', err);
    } finally {
      setTriageLoading(false);
    }
  };

  const fetchUnassignedCount = async () => {
    try {
      const data = await issueApi.searchIssues({ unassigned: true, size: 1 });
      setUnassignedCount(data.totalElements || 0);
    } catch (e) {
      console.error('Failed to fetch unassigned count:', e);
    }
  };

  const handleAnalyticsTimeframeChange = async (timeRange) => {
    try {
      setAnalyticsTimeframe(timeRange);
      setAnalyticsLoading(true);
      const analyticsData = await adminApi.getDashboardAnalytics(timeRange);
      setAnalytics(analyticsData);
    } catch (err) {
      console.error('Failed to load timeframe analytics:', err);
    } finally {
      setAnalyticsLoading(false);
    }
  };

  const fetchData = async ({ silent = false } = {}) => {
    try {
      if (!silent) {
        setLoading(true);
      }
      const [analyticsData, deptsData, catsData, usersData] = await Promise.all([
        adminApi.getDashboardAnalytics(analyticsTimeframe),
        adminApi.getDepartments(),
        adminApi.getCategories(),
        adminApi.getUsers(),
      ]);

      setAnalytics(analyticsData);
      setDepartments(deptsData || []);
      setCategories(catsData || []);
      setUsers(usersData || []);
      const tf = triageFiltersRef.current;
      await Promise.all([
        fetchTriageIssues(tf.filterScope, tf.status, tf.deptId, tf.query, tf.timeRange),
        fetchUnassignedCount(),
      ]);
    } catch (err) {
      console.error('Failed to load admin data:', err);
    } finally {
      if (!silent) {
        setLoading(false);
      }
    }
  };

  useEffect(() => {
    fetchData();
    const handleRemoteUpdate = () => {
      fetchData({ silent: true });
    };
    window.addEventListener('cityreporter:ticket-updated', handleRemoteUpdate);
    window.addEventListener('cityreporter:ticket-reassigned', handleRemoteUpdate);
    return () => {
      window.removeEventListener('cityreporter:ticket-updated', handleRemoteUpdate);
      window.removeEventListener('cityreporter:ticket-reassigned', handleRemoteUpdate);
    };
  }, []);

  useEffect(() => {
    if (!loading) {
      fetchTriageIssues(triageFilter, triageStatus, triageDeptId, triageSearch, triageTimeframe);
    }
  }, [triageFilter, triageStatus, triageDeptId, triageTimeframe]);

  const handleSearchSubmit = (e) => {
    e.preventDefault();
    fetchTriageIssues(triageFilter, triageStatus, triageDeptId, triageSearch, triageTimeframe);
  };

  const filterStaff = (deptId, showAll = false) => {
    if (showAll) {
      const allStaff = users.filter((u) => u.role === 'ROLE_STAFF' || u.role === 'ROLE_ADMIN');
      setDeptStaffList(allStaff);
    } else {
      const staff = users.filter(
        (u) => u.role === 'ROLE_STAFF' && u.departmentId?.toString() === deptId?.toString()
      );
      setDeptStaffList(staff);
    }
  };

  const openAssignModal = (issue) => {
    if (
      issue.assignedStaffId ||
      issue.assignedStaffName ||
      ['RESOLVED', 'CLOSED', 'REJECTED'].includes(issue.status)
    ) {
      return;
    }
    setAssignIssue(issue);
    const initialDeptId = issue.departmentId || departments[0]?.id || '';
    setSelectedDeptId(initialDeptId);
    setShowAllStaff(false);
    filterStaff(initialDeptId, false);
    setSelectedStaffId('');
    setAssignNotes('');
  };

  const handleDeptChange = (e) => {
    const deptId = e.target.value;
    setSelectedDeptId(deptId);
    filterStaff(deptId, showAllStaff);
    setSelectedStaffId('');
  };

  const handleToggleShowAllStaff = (e) => {
    const checked = e.target.checked;
    setShowAllStaff(checked);
    filterStaff(selectedDeptId, checked);
  };

  const handleAssignSubmit = async (e) => {
    e.preventDefault();
    if (!selectedDeptId) return;

    try {
      setAssigning(true);
      await workflowApi.assignStaff(
        assignIssue.id,
        Number(selectedDeptId),
        selectedStaffId ? Number(selectedStaffId) : null,
        assignNotes
      );
      setAssignIssue(null);
      await Promise.all([
        fetchTriageIssues(triageFilter, triageStatus, triageDeptId, triageSearch),
        fetchUnassignedCount(),
      ]);
      const analyticsData = await adminApi.getDashboardAnalytics(analyticsTimeframe);
      setAnalytics(analyticsData);
      window.dispatchEvent(new CustomEvent('cityreporter:ticket-updated'));
    } catch (err) {
      alert(err.response?.data?.message || 'Assignment failed');
    } finally {
      setAssigning(false);
    }
  };

  const handleCreateDept = async (e) => {
    e.preventDefault();
    try {
      await adminApi.createDepartment(newDept);
      setNewDept({ name: '', code: '', contactEmail: '', defaultSlaHours: 48 });
      await fetchData();
      alert('Department registered successfully');
    } catch (err) {
      alert(err.response?.data?.message || 'Failed to create department');
    }
  };

  const handleCreateCat = async (e) => {
    e.preventDefault();
    try {
      await adminApi.createCategory({ ...newCat, departmentId: Number(newCat.departmentId) });
      setNewCat({ name: '', code: '', departmentId: '', defaultPriority: 'MEDIUM', slaHours: 48 });
      await fetchData();
      alert('Category added successfully');
    } catch (err) {
      alert(err.response?.data?.message || 'Failed to create category');
    }
  };

  const handleRoleChange = async (userId, newRole, deptId = null) => {
    try {
      await adminApi.updateUserRole(userId, newRole, deptId);
      await fetchData();
    } catch (err) {
      alert(err.response?.data?.message || 'Failed to update user role');
    }
  };

  const handleAddStaffMember = async (e) => {
    e.preventDefault();
    if (!selectedUserIdToAdd) {
      alert('Please select a registered user to appoint as a municipal staff member.');
      return;
    }
    if (!selectedDeptIdForStaff) {
      alert('Please select a department for the staff member.');
      return;
    }
    try {
      setAddingStaff(true);
      await adminApi.updateUserRole(Number(selectedUserIdToAdd), 'ROLE_STAFF', Number(selectedDeptIdForStaff));
      setShowAddStaffModal(false);
      setSelectedUserIdToAdd('');
      setSelectedDeptIdForStaff('');
      setUserSearchQuery('');
      await fetchData();
      alert('Staff member appointed successfully!');
    } catch (err) {
      alert(err.response?.data?.message || 'Failed to appoint staff member');
    } finally {
      setAddingStaff(false);
    }
  };

  const staffMembers = users.filter((u) => u.role === 'ROLE_STAFF' || u.role === 'ROLE_ADMIN');
  const registeredResidents = users.filter((u) => u.role === 'ROLE_RESIDENT');

  const filteredStaff = staffMembers.filter((u) => {
    const matchesSearch =
      !staffSearchQuery ||
      u.fullName?.toLowerCase().includes(staffSearchQuery.toLowerCase()) ||
      u.email?.toLowerCase().includes(staffSearchQuery.toLowerCase());
    const matchesDept = !staffDeptFilter || u.departmentId?.toString() === staffDeptFilter;
    return matchesSearch && matchesDept;
  });

  const filteredResidentsToAdd = registeredResidents.filter((u) => {
    if (!userSearchQuery) return true;
    const q = userSearchQuery.toLowerCase();
    return (
      u.fullName?.toLowerCase().includes(q) ||
      u.email?.toLowerCase().includes(q) ||
      u.phoneNumber?.toLowerCase().includes(q)
    );
  });

  const triageGrouped = groupItemsByTimeframe(unassignedIssues);
  const triageCounts = {
    all: unassignedIssues.length,
    today: triageGrouped.today.length,
    week: triageGrouped.today.length + triageGrouped.week.length,
    month: triageGrouped.today.length + triageGrouped.week.length + triageGrouped.month.length,
  };

  const inputClass =
    'w-full px-3 py-1.5 rounded-lg border border-zinc-200/80 dark:border-white/[0.08] bg-white dark:bg-[#16181d] text-zinc-900 dark:text-zinc-100 placeholder-zinc-400 dark:placeholder-zinc-500 text-xs focus:outline-none focus:border-zinc-400 dark:focus:border-white/[0.2]';

  const renderIssueRow = (issue) => (
    <div
      key={issue.id}
      className="p-4 sm:px-5 flex flex-col md:flex-row md:items-center justify-between gap-4 hover:bg-zinc-50/70 dark:hover:bg-white/[0.02] transition-colors"
    >
      <div className="space-y-1.5 flex-1 min-w-0">
        <div className="flex flex-wrap items-center gap-2">
          <span className="text-[11px] font-mono text-zinc-500 dark:text-zinc-400">
            {issue.trackingNumber}
          </span>
          <StatusBadge status={issue.status} />
          <PriorityBadge priority={issue.priority} />

          {issue.departmentName && (
            <span className="text-[11px] font-medium text-zinc-500 dark:text-zinc-400">
              {issue.departmentName}
            </span>
          )}

          {issue.assignedStaffName ? (
            <span className="text-[11px] font-medium text-zinc-700 dark:text-zinc-300 bg-zinc-100 dark:bg-white/[0.06] px-2 py-0.5 rounded-md">
              {issue.assignedStaffName}
            </span>
          ) : (
            <span className="text-[11px] font-medium text-amber-700 dark:text-amber-400 bg-amber-500/10 px-2 py-0.5 rounded-md">
              Unassigned
            </span>
          )}
        </div>

        <h4 className="text-sm font-medium text-zinc-900 dark:text-zinc-100 truncate">
          {issue.title}
        </h4>

        <div className="flex flex-wrap items-center gap-x-2.5 gap-y-1 text-xs text-zinc-500 dark:text-zinc-400">
          {issue.addressText && (
            <span className="inline-flex items-center gap-1">
              <MapPin className="w-3 h-3 text-zinc-400" />
              {issue.addressText}
            </span>
          )}
          <span>·</span>
          <span>{issue.categoryName}</span>
          {issue.createdAt && (
            <>
              <span>·</span>
              <span className="inline-flex items-center gap-1">
                <Clock className="w-3 h-3 text-zinc-400" />
                {new Date(issue.createdAt).toLocaleDateString()}
              </span>
            </>
          )}
        </div>
      </div>

      <div className="flex items-center gap-2 shrink-0">
        <Link
          to={`/issues/${issue.id}`}
          state={{ from: `${location.pathname}${location.search}` }}
          className="px-3 py-1.5 rounded-lg border border-zinc-200/80 dark:border-white/[0.08] bg-white dark:bg-white/[0.03] hover:bg-zinc-50 dark:hover:bg-white/[0.07] text-xs font-medium text-zinc-700 dark:text-zinc-300 transition-colors"
        >
          Details
        </Link>
        {!issue.assignedStaffId && !issue.assignedStaffName && !['RESOLVED', 'CLOSED', 'REJECTED'].includes(issue.status) && (
          <button
            type="button"
            onClick={() => openAssignModal(issue)}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-zinc-900 hover:bg-zinc-800 dark:bg-zinc-100 dark:hover:bg-white text-white dark:text-zinc-950 text-xs font-medium transition-colors cursor-pointer"
          >
            <UserCheck className="w-3.5 h-3.5" />
            <span>Assign</span>
          </button>
        )}
        <button
          type="button"
          onClick={() => setDeleteTargetIssue(issue)}
          title="Permanently Delete Issue"
          aria-label="Delete Issue"
          className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg border border-rose-500/25 bg-rose-500/[0.06] hover:bg-rose-500/15 text-rose-600 dark:text-rose-400 text-xs font-medium transition-colors cursor-pointer"
        >
          <Trash2 className="w-3.5 h-3.5" />
          <span>Delete</span>
        </button>
      </div>
    </div>
  );

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-7 space-y-6">
      {/* Minimal Header */}
      <header className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 pb-5 border-b border-zinc-200/70 dark:border-white/[0.06]">
        <div>
          <h1 className="text-xl sm:text-2xl font-semibold tracking-tight text-zinc-950 dark:text-zinc-50">
            {ADMIN_TAB_META[activeTab]?.title || 'Operations & Analytics'}
          </h1>
          <p className="text-xs sm:text-sm text-zinc-500 dark:text-zinc-400 mt-1">
            {ADMIN_TAB_META[activeTab]?.subtitle}
          </p>
        </div>

        <button
          type="button"
          onClick={
            activeTab === 'triage'
              ? () =>
                  fetchTriageIssues(
                    triageFilter,
                    triageStatus,
                    triageDeptId,
                    triageSearch,
                    triageTimeframe
                  )
              : fetchData
          }
          className="self-start sm:self-auto inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-white dark:bg-[#111215] hover:bg-zinc-50 dark:hover:bg-white/[0.05] border border-zinc-200/80 dark:border-white/[0.08] text-xs font-medium text-zinc-700 dark:text-zinc-300 transition-colors cursor-pointer"
        >
          <RefreshCw
            className={`w-3.5 h-3.5 text-zinc-400 ${
              activeTab === 'triage' && triageLoading ? 'animate-spin' : ''
            }`}
          />
          <span>Refresh</span>
        </button>
      </header>

      {/* Clean Underline Tabs */}
      <nav className="flex items-center gap-6 border-b border-zinc-200/70 dark:border-white/[0.06] overflow-x-auto">
        {[
          { id: 'analytics', label: 'Overview' },
          {
            id: 'triage',
            label: 'Triage & Assignments',
            badge: unassignedCount > 0 ? unassignedCount : null,
          },
          { id: 'departments', label: 'Departments & Categories' },
          { id: 'users', label: 'Staff Directory' },
        ].map((tab) => {
          const isActive = activeTab === tab.id;
          return (
            <button
              key={tab.id}
              type="button"
              onClick={() => setActiveTab(tab.id)}
              className={`inline-flex items-center gap-2 pb-2.5 text-xs font-medium border-b-2 transition-colors whitespace-nowrap cursor-pointer ${
                isActive
                  ? 'border-zinc-950 dark:border-zinc-100 text-zinc-950 dark:text-zinc-50'
                  : 'border-transparent text-zinc-500 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-200'
              }`}
            >
              <span>{tab.label}</span>
              {tab.badge != null && (
                <span className="px-1.5 py-0.5 rounded-md bg-zinc-100 dark:bg-white/[0.08] text-zinc-700 dark:text-zinc-300 text-[10px] font-mono tabular-nums">
                  {tab.badge}
                </span>
              )}
            </button>
          );
        })}
      </nav>

      {loading ? (
        <div className="py-20 flex flex-col items-center justify-center text-zinc-400">
          <RefreshCw className="w-5 h-5 animate-spin mb-2" />
          <p className="text-xs font-medium">Loading analytics...</p>
        </div>
      ) : activeTab === 'analytics' && !analytics ? (
        <div className="py-16 text-center bg-white dark:bg-[#111215] rounded-xl border border-zinc-200/80 dark:border-white/[0.08] space-y-3">
          <AlertTriangle className="w-6 h-6 text-rose-500 mx-auto" />
          <p className="text-xs font-medium text-zinc-800 dark:text-zinc-200">
            Unable to load municipal analytics right now.
          </p>
          <button
            type="button"
            onClick={fetchData}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-zinc-900 hover:bg-zinc-800 dark:bg-zinc-100 dark:hover:bg-white text-white dark:text-zinc-950 text-xs font-medium cursor-pointer"
          >
            <RefreshCw className="w-3.5 h-3.5" />
            <span>Retry</span>
          </button>
        </div>
      ) : activeTab === 'analytics' && analytics ? (
        <div className="space-y-6">
          {/* Analytics Time Horizon Header */}
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
            <h2 className="text-sm font-semibold text-zinc-900 dark:text-zinc-100">
              Summary
            </h2>

            <div className="inline-flex p-0.5 bg-zinc-100/80 dark:bg-white/[0.04] border border-zinc-200/70 dark:border-white/[0.06] rounded-lg gap-0.5 self-start sm:self-auto">
              {[
                { id: 'all', label: 'All Time' },
                { id: 'today', label: 'Today', count: analytics.summary?.issuesToday },
                { id: 'week', label: 'This Week', count: analytics.summary?.issuesThisWeek },
                { id: 'month', label: 'This Month', count: analytics.summary?.issuesThisMonth },
              ].map((tab) => {
                const isActive = analyticsTimeframe === tab.id;
                return (
                  <button
                    key={tab.id}
                    type="button"
                    onClick={() => handleAnalyticsTimeframeChange(tab.id)}
                    disabled={analyticsLoading}
                    className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-md text-xs font-medium transition-colors cursor-pointer ${
                      isActive
                        ? 'bg-white dark:bg-white/[0.1] text-zinc-950 dark:text-zinc-50 shadow-2xs'
                        : 'text-zinc-600 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-200'
                    }`}
                  >
                    <span>{tab.label}</span>
                    {typeof tab.count === 'number' && (
                      <span className="text-[11px] tabular-nums text-zinc-400 dark:text-zinc-500">
                        {tab.count}
                      </span>
                    )}
                  </button>
                );
              })}
            </div>
          </div>

          {/* 4 Minimal, Spacious KPI Cards */}
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
            <div className="bg-white dark:bg-[#111215] rounded-xl border border-zinc-200/80 dark:border-white/[0.08] p-5 flex flex-col justify-between gap-3">
              <span className="text-xs font-medium text-zinc-500 dark:text-zinc-400">
                Total Reports
              </span>
              <span className="text-2xl font-semibold tracking-tight text-zinc-950 dark:text-zinc-50 tabular-nums">
                {analytics.summary.totalIssues}
              </span>
              <span className="text-[11px] text-zinc-400 dark:text-zinc-500 tabular-nums">
                {analytics.summary.issuesThisWeek ?? 0} this week · {analytics.summary.issuesThisMonth ?? 0} this month
              </span>
            </div>

            <div className="bg-white dark:bg-[#111215] rounded-xl border border-zinc-200/80 dark:border-white/[0.08] p-5 flex flex-col justify-between gap-3">
              <span className="text-xs font-medium text-zinc-500 dark:text-zinc-400">
                Active Queue
              </span>
              <span className="text-2xl font-semibold tracking-tight text-zinc-950 dark:text-zinc-50 tabular-nums">
                {analytics.summary.activeIssues}
              </span>
              <span
                className={`inline-flex items-center gap-1.5 text-[11px] tabular-nums ${
                  analytics.summary.overdueIssues > 0
                    ? 'text-rose-600 dark:text-rose-400 font-medium'
                    : 'text-zinc-400 dark:text-zinc-500'
                }`}
              >
                <span
                  className={`w-1.5 h-1.5 rounded-full ${
                    analytics.summary.overdueIssues > 0 ? 'bg-rose-500' : 'bg-zinc-400'
                  }`}
                />
                <span>{analytics.summary.overdueIssues} overdue SLA</span>
              </span>
            </div>

            <div className="bg-white dark:bg-[#111215] rounded-xl border border-zinc-200/80 dark:border-white/[0.08] p-5 flex flex-col justify-between gap-3">
              <span className="text-xs font-medium text-zinc-500 dark:text-zinc-400">
                Resolved
              </span>
              <span className="text-2xl font-semibold tracking-tight text-zinc-950 dark:text-zinc-50 tabular-nums">
                {analytics.summary.resolvedIssues}
              </span>
              <span className="text-[11px] text-zinc-400 dark:text-zinc-500 tabular-nums">
                {analytics.summary.closedIssues} closed
              </span>
            </div>

            <div className="bg-white dark:bg-[#111215] rounded-xl border border-zinc-200/80 dark:border-white/[0.08] p-5 flex flex-col justify-between gap-3">
              <span className="text-xs font-medium text-zinc-500 dark:text-zinc-400">
                SLA Compliance
              </span>
              <span className="text-2xl font-semibold tracking-tight text-zinc-950 dark:text-zinc-50 tabular-nums">
                {analytics.summary.overallSlaComplianceRate}%
              </span>
              <div className="w-full h-1 rounded-full bg-zinc-100 dark:bg-white/[0.07] overflow-hidden">
                <div
                  className="h-full rounded-full bg-zinc-900 dark:bg-zinc-100 transition-all duration-300"
                  style={{
                    width: `${Math.min(100, Math.max(0, Number(analytics.summary.overallSlaComplianceRate) || 0))}%`,
                  }}
                />
              </div>
            </div>
          </div>

          {/* Department Performance Table */}
          <div className="bg-white dark:bg-[#111215] rounded-xl border border-zinc-200/80 dark:border-white/[0.08] overflow-hidden">
            <div className="px-5 py-4 border-b border-zinc-200/70 dark:border-white/[0.06]">
              <h3 className="text-sm font-semibold text-zinc-900 dark:text-zinc-100">
                Department Performance
              </h3>
            </div>

            <div className="overflow-x-auto">
              <table className="w-full text-left border-collapse text-xs">
                <thead>
                  <tr className="border-b border-zinc-200/70 dark:border-white/[0.06] text-zinc-500 dark:text-zinc-400 font-medium text-[11px]">
                    <th className="py-3 px-5">Department</th>
                    <th className="py-3 px-4">Total</th>
                    <th className="py-3 px-4">In Progress</th>
                    <th className="py-3 px-4">Resolved</th>
                    <th className="py-3 px-4">Overdue</th>
                    <th className="py-3 px-5 text-right">SLA Compliance</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-zinc-100 dark:divide-white/[0.05]">
                  {analytics.departmentPerformance.map((dept) => (
                    <tr
                      key={dept.departmentId}
                      className="hover:bg-zinc-50/60 dark:hover:bg-white/[0.02] transition-colors"
                    >
                      <td className="py-3.5 px-5 font-medium text-zinc-900 dark:text-zinc-100">
                        {dept.departmentName}
                      </td>
                      <td className="py-3.5 px-4 text-zinc-600 dark:text-zinc-300 tabular-nums">
                        {dept.totalAssigned}
                      </td>
                      <td className="py-3.5 px-4 text-zinc-600 dark:text-zinc-300 tabular-nums">
                        {dept.inProgress}
                      </td>
                      <td className="py-3.5 px-4 text-emerald-600 dark:text-emerald-400 font-medium tabular-nums">
                        {dept.resolved}
                      </td>
                      <td className="py-3.5 px-4 text-rose-600 dark:text-rose-400 font-medium tabular-nums">
                        {dept.overdue}
                      </td>
                      <td className="py-3.5 px-5 text-right tabular-nums">
                        <span
                          className={`font-medium ${
                            dept.slaCompliancePercentage >= 90
                              ? 'text-emerald-600 dark:text-emerald-400'
                              : 'text-amber-600 dark:text-amber-400'
                          }`}
                        >
                          {dept.slaCompliancePercentage}%
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>

          {/* Category Distribution */}
          <div className="bg-white dark:bg-[#111215] rounded-xl border border-zinc-200/80 dark:border-white/[0.08] p-5 space-y-4">
            <h3 className="text-sm font-semibold text-zinc-900 dark:text-zinc-100">
              Breakdown by Category
            </h3>
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-2.5">
              {analytics.categoryDistribution.map((cat, i) => (
                <div
                  key={i}
                  className="px-3.5 py-2.5 rounded-lg bg-zinc-50/70 dark:bg-white/[0.02] border border-zinc-200/70 dark:border-white/[0.06] flex items-center justify-between gap-2"
                >
                  <span className="text-xs font-medium text-zinc-700 dark:text-zinc-300 truncate">
                    {cat.categoryName}
                  </span>
                  <span className="text-xs font-semibold text-zinc-900 dark:text-zinc-100 tabular-nums">
                    {cat.count}
                  </span>
                </div>
              ))}
            </div>
          </div>
        </div>
      ) : activeTab === 'triage' ? (
        /* Complaints Triage & Staff Assignment */
        <div className="space-y-5">
          <TimeframeFilterBar
            activeTimeframe={triageTimeframe}
            onChangeTimeframe={(t) => setTriageTimeframe(t)}
            counts={triageCounts}
            allowGrouping={true}
            isGrouped={isGroupedByTime}
            onToggleGrouping={(g) => setIsGroupedByTime(g)}
          />

          {/* Scope & Filter Controls */}
          <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-3">
            <div className="inline-flex p-0.5 bg-zinc-100/80 dark:bg-white/[0.04] border border-zinc-200/70 dark:border-white/[0.06] rounded-lg gap-0.5 self-start">
              <button
                type="button"
                onClick={() => setTriageFilter('unassigned')}
                className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-md text-xs font-medium transition-colors cursor-pointer ${
                  triageFilter === 'unassigned'
                    ? 'bg-white dark:bg-white/[0.1] text-zinc-950 dark:text-zinc-50 shadow-2xs'
                    : 'text-zinc-600 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-200'
                }`}
              >
                <span>Unassigned</span>
                {unassignedCount > 0 && (
                  <span className="text-[11px] tabular-nums text-zinc-400 dark:text-zinc-500">
                    {unassignedCount}
                  </span>
                )}
              </button>

              <button
                type="button"
                onClick={() => setTriageFilter('assigned')}
                className={`px-2.5 py-1 rounded-md text-xs font-medium transition-colors cursor-pointer ${
                  triageFilter === 'assigned'
                    ? 'bg-white dark:bg-white/[0.1] text-zinc-950 dark:text-zinc-50 shadow-2xs'
                    : 'text-zinc-600 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-200'
                }`}
              >
                Assigned
              </button>

              <button
                type="button"
                onClick={() => setTriageFilter('all')}
                className={`px-2.5 py-1 rounded-md text-xs font-medium transition-colors cursor-pointer ${
                  triageFilter === 'all'
                    ? 'bg-white dark:bg-white/[0.1] text-zinc-950 dark:text-zinc-50 shadow-2xs'
                    : 'text-zinc-600 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-200'
                }`}
              >
                All
              </button>
            </div>

            <div className="flex flex-wrap items-center gap-2 flex-1 lg:justify-end">
              <div className="relative min-w-[160px]">
                <select
                  value={triageDeptId}
                  onChange={(e) => setTriageDeptId(e.target.value)}
                  className="w-full appearance-none pl-3 pr-7 py-1.5 rounded-lg border border-zinc-200/80 dark:border-white/[0.08] text-xs bg-white dark:bg-[#111215] text-zinc-700 dark:text-zinc-300 focus:outline-none cursor-pointer"
                >
                  <option value="ALL">All Departments</option>
                  {departments.map((d) => (
                    <option key={d.id} value={d.id}>
                      {d.name} ({d.code})
                    </option>
                  ))}
                </select>
                <ChevronDown className="w-3.5 h-3.5 text-zinc-400 absolute right-2 top-1/2 -translate-y-1/2 pointer-events-none" />
              </div>

              <div className="relative min-w-[130px]">
                <select
                  value={triageStatus}
                  onChange={(e) => setTriageStatus(e.target.value)}
                  className="w-full appearance-none pl-3 pr-7 py-1.5 rounded-lg border border-zinc-200/80 dark:border-white/[0.08] text-xs bg-white dark:bg-[#111215] text-zinc-700 dark:text-zinc-300 focus:outline-none cursor-pointer"
                >
                  <option value="ALL">All Statuses</option>
                  <option value="REPORTED">REPORTED</option>
                  <option value="UNDER_REVIEW">UNDER_REVIEW</option>
                  <option value="ASSIGNED">ASSIGNED</option>
                  <option value="IN_PROGRESS">IN_PROGRESS</option>
                  <option value="RESOLVED">RESOLVED</option>
                  <option value="CLOSED">CLOSED</option>
                  <option value="REOPENED">REOPENED</option>
                </select>
                <ChevronDown className="w-3.5 h-3.5 text-zinc-400 absolute right-2 top-1/2 -translate-y-1/2 pointer-events-none" />
              </div>

              <form onSubmit={handleSearchSubmit} className="flex items-center gap-1.5 flex-1 sm:flex-initial min-w-[200px]">
                <div className="relative flex-1">
                  <Search className="w-3.5 h-3.5 text-zinc-400 absolute left-2.5 top-1/2 -translate-y-1/2 pointer-events-none" />
                  <input
                    type="text"
                    placeholder="Tracking #, title..."
                    value={triageSearch}
                    onChange={(e) => setTriageSearch(e.target.value)}
                    className="w-full pl-8 pr-6 py-1.5 rounded-lg border border-zinc-200/80 dark:border-white/[0.08] bg-white dark:bg-[#111215] text-zinc-900 dark:text-zinc-100 placeholder-zinc-400 text-xs focus:outline-none"
                  />
                  {triageSearch && (
                    <button
                      type="button"
                      onClick={() => {
                        setTriageSearch('');
                        fetchTriageIssues(triageFilter, triageStatus, triageDeptId, '');
                      }}
                      className="absolute right-2 top-1/2 -translate-y-1/2 text-zinc-400 hover:text-zinc-700 dark:hover:text-zinc-200 cursor-pointer"
                    >
                      <X className="w-3 h-3" />
                    </button>
                  )}
                </div>
                <button
                  type="submit"
                  className="px-3 py-1.5 bg-zinc-900 hover:bg-zinc-800 dark:bg-zinc-100 dark:hover:bg-white text-white dark:text-zinc-950 rounded-lg text-xs font-medium transition-colors cursor-pointer"
                >
                  Filter
                </button>
              </form>
            </div>
          </div>

          {/* Issues List */}
          {triageLoading ? (
            <div className="py-16 flex flex-col items-center justify-center text-zinc-400 space-y-2">
              <RefreshCw className="w-5 h-5 animate-spin" />
              <p className="text-xs font-medium">Loading tickets...</p>
            </div>
          ) : unassignedIssues.length === 0 ? (
            <div className="py-14 text-center text-xs text-zinc-400 bg-white dark:bg-[#111215] border border-zinc-200/80 dark:border-white/[0.08] rounded-xl space-y-1.5">
              <CheckCircle2 className="w-6 h-6 text-zinc-400 mx-auto" />
              <p className="font-medium text-zinc-800 dark:text-zinc-200">
                No issues match the selected filters
              </p>
              <p className="text-zinc-500">
                {triageFilter === 'unassigned'
                  ? 'All complaints have been assigned to field maintenance staff.'
                  : 'Try adjusting the department, status, or search filters.'}
              </p>
            </div>
          ) : isGroupedByTime && triageTimeframe === 'all' ? (
            <div className="space-y-6">
              {TIMEFRAME_SECTIONS.map((sec) => {
                const groupIssues = triageGrouped[sec.key] || [];
                if (groupIssues.length === 0) return null;

                return (
                  <div key={sec.key} className="space-y-2.5">
                    <div className="flex items-center justify-between pb-1.5 border-b border-zinc-200/70 dark:border-white/[0.06]">
                      <div className="flex items-center gap-2">
                        <h4 className="text-xs font-semibold text-zinc-900 dark:text-zinc-100">
                          {sec.label}
                        </h4>
                        <span className="text-[11px] font-mono text-zinc-400 tabular-nums">
                          {groupIssues.length}
                        </span>
                      </div>
                      <span className="text-[11px] text-zinc-400 hidden sm:inline">
                        {sec.description}
                      </span>
                    </div>

                    <div className="divide-y divide-zinc-100 dark:divide-white/[0.05] border border-zinc-200/80 dark:border-white/[0.08] rounded-xl overflow-hidden bg-white dark:bg-[#111215]">
                      {groupIssues.map((issue) => renderIssueRow(issue))}
                    </div>
                  </div>
                );
              })}
            </div>
          ) : (
            <div className="divide-y divide-zinc-100 dark:divide-white/[0.05] border border-zinc-200/80 dark:border-white/[0.08] rounded-xl overflow-hidden bg-white dark:bg-[#111215]">
              {unassignedIssues.map((issue) => renderIssueRow(issue))}
            </div>
          )}
        </div>
      ) : activeTab === 'departments' ? (
        /* Departments & Categories CRUD */
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          <div className="bg-white dark:bg-[#111215] rounded-xl border border-zinc-200/80 dark:border-white/[0.08] p-5 space-y-4">
            <h3 className="text-sm font-semibold text-zinc-900 dark:text-zinc-100 border-b border-zinc-100 dark:border-white/[0.06] pb-2.5">
              Register Department
            </h3>
            <form onSubmit={handleCreateDept} className="space-y-3">
              <div>
                <label className="block text-xs font-medium text-zinc-600 dark:text-zinc-400 mb-1">
                  Department Name *
                </label>
                <input
                  type="text"
                  required
                  placeholder="e.g. Parks & Recreation"
                  value={newDept.name}
                  onChange={(e) => setNewDept({ ...newDept, name: e.target.value })}
                  className={inputClass}
                />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-medium text-zinc-600 dark:text-zinc-400 mb-1">
                    Code *
                  </label>
                  <input
                    type="text"
                    required
                    placeholder="PARKS"
                    value={newDept.code}
                    onChange={(e) => setNewDept({ ...newDept, code: e.target.value })}
                    className={inputClass}
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-zinc-600 dark:text-zinc-400 mb-1">
                    Default SLA (Hours)
                  </label>
                  <input
                    type="number"
                    value={newDept.defaultSlaHours}
                    onChange={(e) => setNewDept({ ...newDept, defaultSlaHours: Number(e.target.value) })}
                    className={inputClass}
                  />
                </div>
              </div>
              <div>
                <label className="block text-xs font-medium text-zinc-600 dark:text-zinc-400 mb-1">
                  Contact Email
                </label>
                <input
                  type="email"
                  placeholder="parks@citygov.org"
                  value={newDept.contactEmail}
                  onChange={(e) => setNewDept({ ...newDept, contactEmail: e.target.value })}
                  className={inputClass}
                />
              </div>
              <button
                type="submit"
                className="w-full py-2 bg-zinc-900 hover:bg-zinc-800 dark:bg-zinc-100 dark:hover:bg-white text-white dark:text-zinc-950 rounded-lg text-xs font-medium transition-colors cursor-pointer"
              >
                Create Department
              </button>
            </form>

            <div className="pt-4 border-t border-zinc-100 dark:border-white/[0.06]">
              <h4 className="text-xs font-medium text-zinc-500 dark:text-zinc-400 mb-2">
                Departments ({departments.length})
              </h4>
              <div className="space-y-1.5 max-h-48 overflow-y-auto">
                {departments.map((d) => (
                  <div
                    key={d.id}
                    className="px-3 py-2 rounded-lg bg-zinc-50/80 dark:bg-white/[0.02] border border-zinc-200/60 dark:border-white/[0.05] text-xs flex justify-between items-center"
                  >
                    <span className="font-medium text-zinc-800 dark:text-zinc-200">
                      {d.name} ({d.code})
                    </span>
                    <span className="text-zinc-500 dark:text-zinc-400 tabular-nums">
                      {d.defaultSlaHours}h SLA
                    </span>
                  </div>
                ))}
              </div>
            </div>
          </div>

          <div className="bg-white dark:bg-[#111215] rounded-xl border border-zinc-200/80 dark:border-white/[0.08] p-5 space-y-4">
            <h3 className="text-sm font-semibold text-zinc-900 dark:text-zinc-100 border-b border-zinc-100 dark:border-white/[0.06] pb-2.5">
              Add Issue Category
            </h3>
            <form onSubmit={handleCreateCat} className="space-y-3">
              <div>
                <label className="block text-xs font-medium text-zinc-600 dark:text-zinc-400 mb-1">
                  Category Name *
                </label>
                <input
                  type="text"
                  required
                  placeholder="e.g. Broken Park Bench"
                  value={newCat.name}
                  onChange={(e) => setNewCat({ ...newCat, name: e.target.value })}
                  className={inputClass}
                />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-medium text-zinc-600 dark:text-zinc-400 mb-1">
                    Code *
                  </label>
                  <input
                    type="text"
                    required
                    placeholder="PARK_BENCH"
                    value={newCat.code}
                    onChange={(e) => setNewCat({ ...newCat, code: e.target.value })}
                    className={inputClass}
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-zinc-600 dark:text-zinc-400 mb-1">
                    Department *
                  </label>
                  <select
                    required
                    value={newCat.departmentId}
                    onChange={(e) => setNewCat({ ...newCat, departmentId: e.target.value })}
                    className={inputClass}
                  >
                    <option value="">Select Dept</option>
                    {departments.map((d) => (
                      <option key={d.id} value={d.id}>
                        {d.name}
                      </option>
                    ))}
                  </select>
                </div>
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-medium text-zinc-600 dark:text-zinc-400 mb-1">
                    Default Priority
                  </label>
                  <select
                    value={newCat.defaultPriority}
                    onChange={(e) => setNewCat({ ...newCat, defaultPriority: e.target.value })}
                    className={inputClass}
                  >
                    <option value="LOW">LOW</option>
                    <option value="MEDIUM">MEDIUM</option>
                    <option value="HIGH">HIGH</option>
                    <option value="CRITICAL">CRITICAL</option>
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-medium text-zinc-600 dark:text-zinc-400 mb-1">
                    SLA Hours
                  </label>
                  <input
                    type="number"
                    value={newCat.slaHours}
                    onChange={(e) => setNewCat({ ...newCat, slaHours: Number(e.target.value) })}
                    className={inputClass}
                  />
                </div>
              </div>
              <button
                type="submit"
                className="w-full py-2 bg-zinc-900 hover:bg-zinc-800 dark:bg-zinc-100 dark:hover:bg-white text-white dark:text-zinc-950 rounded-lg text-xs font-medium transition-colors cursor-pointer"
              >
                Create Category
              </button>
            </form>

            <div className="pt-4 border-t border-zinc-100 dark:border-white/[0.06]">
              <h4 className="text-xs font-medium text-zinc-500 dark:text-zinc-400 mb-2">
                Active Categories ({categories.length})
              </h4>
              <div className="space-y-1.5 max-h-48 overflow-y-auto">
                {categories.map((c) => (
                  <div
                    key={c.id}
                    className="px-3 py-2 rounded-lg bg-zinc-50/80 dark:bg-white/[0.02] border border-zinc-200/60 dark:border-white/[0.05] text-xs flex justify-between items-center"
                  >
                    <span className="font-medium text-zinc-800 dark:text-zinc-200">{c.name}</span>
                    <span className="text-zinc-500 dark:text-zinc-400 tabular-nums">
                      {c.slaHours}h · {c.defaultPriority}
                    </span>
                  </div>
                ))}
              </div>
            </div>
          </div>
        </div>
      ) : (
        /* Municipal Staff Directory & Management */
        <div className="bg-white dark:bg-[#111215] rounded-xl border border-zinc-200/80 dark:border-white/[0.08] p-5 space-y-5">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
            <div>
              <h3 className="text-sm font-semibold text-zinc-900 dark:text-zinc-100">
                Staff Directory ({staffMembers.length})
              </h3>
              <p className="text-xs text-zinc-500 dark:text-zinc-400 mt-0.5">
                Municipal field personnel and administrators.
              </p>
            </div>
            <button
              type="button"
              onClick={() => {
                setSelectedUserIdToAdd('');
                setSelectedDeptIdForStaff(departments[0]?.id?.toString() || '');
                setUserSearchQuery('');
                setShowAddStaffModal(true);
              }}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 bg-zinc-900 hover:bg-zinc-800 dark:bg-zinc-100 dark:hover:bg-white text-white dark:text-zinc-950 rounded-lg text-xs font-medium transition-colors self-start sm:self-auto cursor-pointer"
            >
              <UserPlus className="w-3.5 h-3.5" />
              <span>Add Staff Member</span>
            </button>
          </div>

          <div className="flex flex-col sm:flex-row items-center justify-between gap-3">
            <div className="flex items-center gap-2 w-full sm:w-auto flex-1 max-w-sm">
              <input
                type="text"
                placeholder="Search staff by name or email..."
                value={staffSearchQuery}
                onChange={(e) => setStaffSearchQuery(e.target.value)}
                className={inputClass}
              />
              {staffSearchQuery && (
                <button
                  type="button"
                  onClick={() => setStaffSearchQuery('')}
                  className="text-xs text-zinc-400 hover:text-zinc-700 dark:hover:text-zinc-200 px-1 cursor-pointer"
                >
                  Clear
                </button>
              )}
            </div>

            <div className="flex items-center gap-2 w-full sm:w-auto">
              <label className="text-xs font-medium text-zinc-500 dark:text-zinc-400 whitespace-nowrap">
                Department
              </label>
              <select
                value={staffDeptFilter}
                onChange={(e) => setStaffDeptFilter(e.target.value)}
                className="px-3 py-1.5 rounded-lg border border-zinc-200/80 dark:border-white/[0.08] text-xs bg-white dark:bg-[#16181d] text-zinc-700 dark:text-zinc-200 focus:outline-none"
              >
                <option value="">All Departments</option>
                {departments.map((d) => (
                  <option key={d.id} value={d.id.toString()}>
                    {d.name}
                  </option>
                ))}
              </select>
            </div>
          </div>

          <div className="overflow-x-auto border border-zinc-200/70 dark:border-white/[0.06] rounded-xl">
            <table className="w-full text-left border-collapse text-xs">
              <thead>
                <tr className="bg-zinc-50/70 dark:bg-white/[0.02] border-b border-zinc-200/70 dark:border-white/[0.06] text-zinc-500 dark:text-zinc-400 font-medium text-[11px]">
                  <th className="py-3 px-4">Staff Member</th>
                  <th className="py-3 px-4">Email</th>
                  <th className="py-3 px-4">Role</th>
                  <th className="py-3 px-4">Assigned Department</th>
                  <th className="py-3 px-4 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-zinc-100 dark:divide-white/[0.05]">
                {filteredStaff.length === 0 ? (
                  <tr>
                    <td colSpan={5} className="py-8 text-center text-zinc-400 dark:text-zinc-500">
                      {staffMembers.length === 0
                        ? "No municipal staff members appointed yet. Click 'Add Staff Member' to appoint registered users."
                        : 'No staff members match the active search or department filter.'}
                    </td>
                  </tr>
                ) : (
                  filteredStaff.map((u) => (
                    <tr
                      key={u.id}
                      className="hover:bg-zinc-50/60 dark:hover:bg-white/[0.02] transition-colors"
                    >
                      <td className="py-3 px-4">
                        <div className="font-medium text-zinc-900 dark:text-zinc-100">{u.fullName}</div>
                        {u.phoneNumber && (
                          <div className="text-[11px] text-zinc-400 font-mono">{u.phoneNumber}</div>
                        )}
                      </td>
                      <td className="py-3 px-4 text-zinc-600 dark:text-zinc-400 font-mono text-[11px]">
                        {u.email}
                      </td>
                      <td className="py-3 px-4">
                        <span className="px-2 py-0.5 rounded-md bg-zinc-100 dark:bg-white/[0.06] text-zinc-700 dark:text-zinc-300 font-medium text-[11px]">
                          {u.role.replace('ROLE_', '')}
                        </span>
                      </td>
                      <td className="py-3 px-4">
                        {u.role === 'ROLE_STAFF' ? (
                          <select
                            value={u.departmentId || ''}
                            onChange={(e) => handleRoleChange(u.id, 'ROLE_STAFF', Number(e.target.value))}
                            className="px-2.5 py-1 bg-white dark:bg-[#16181d] border border-zinc-200/80 dark:border-white/[0.08] rounded-lg text-xs font-medium text-zinc-700 dark:text-zinc-200 focus:outline-none cursor-pointer"
                          >
                            <option value="">Unassigned</option>
                            {departments.map((d) => (
                              <option key={d.id} value={d.id}>
                                {d.name}
                              </option>
                            ))}
                          </select>
                        ) : (
                          <span className="text-zinc-500 dark:text-zinc-400 font-medium">
                            {u.departmentName || 'Executive Administration'}
                          </span>
                        )}
                      </td>
                      <td className="py-3 px-4 text-right">
                        {u.role === 'ROLE_STAFF' ? (
                          <button
                            type="button"
                            onClick={() => {
                              if (
                                window.confirm(
                                  `Are you sure you want to remove ${u.fullName} from municipal staff? They will revert to a standard registered resident account.`
                                )
                              ) {
                                handleRoleChange(u.id, 'ROLE_RESIDENT', null);
                              }
                            }}
                            className="px-2.5 py-1 text-rose-600 dark:text-rose-400 hover:bg-rose-500/10 rounded-lg font-medium transition-colors cursor-pointer"
                          >
                            Remove
                          </button>
                        ) : (
                          <span className="text-[11px] text-zinc-400">Admin</span>
                        )}
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* Assignment Modal */}
      {assignIssue && !assignIssue.assignedStaffId && !assignIssue.assignedStaffName && (
        <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white dark:bg-[#111215] rounded-xl max-w-md w-full p-6 shadow-xl border border-zinc-200/80 dark:border-white/[0.08] space-y-4">
            <div className="flex items-start justify-between gap-2 border-b border-zinc-100 dark:border-white/[0.06] pb-3">
              <div>
                <h3 className="text-sm font-semibold text-zinc-900 dark:text-zinc-100">
                  Assign Ticket
                </h3>
                <span className="text-xs font-mono text-zinc-500 dark:text-zinc-400 mt-0.5 inline-block">
                  {assignIssue.trackingNumber}
                </span>
              </div>
              <button
                type="button"
                onClick={() => setAssignIssue(null)}
                className="text-zinc-400 hover:text-zinc-700 dark:hover:text-zinc-200 p-1 rounded cursor-pointer"
                aria-label="Close"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <div className="p-3 bg-zinc-50 dark:bg-white/[0.03] border border-zinc-200/70 dark:border-white/[0.06] rounded-lg space-y-1">
              <h4 className="text-xs font-medium text-zinc-900 dark:text-zinc-100 line-clamp-1">
                {assignIssue.title}
              </h4>
              <div className="flex flex-wrap items-center gap-x-2 text-[11px] text-zinc-500 dark:text-zinc-400">
                <span>Dept: {assignIssue.departmentName || 'None'}</span>
                <span>·</span>
                <span>Status: Unassigned</span>
              </div>
            </div>

            <form onSubmit={handleAssignSubmit} className="space-y-4">
              <div>
                <label className="block text-xs font-medium text-zinc-600 dark:text-zinc-400 mb-1">
                  Target Municipal Department *
                </label>
                <select
                  required
                  value={selectedDeptId}
                  onChange={handleDeptChange}
                  className={inputClass}
                >
                  {departments.map((d) => (
                    <option key={d.id} value={d.id}>
                      {d.name} ({d.code})
                    </option>
                  ))}
                </select>
              </div>

              <div className="space-y-1.5">
                <div className="flex items-center justify-between">
                  <label className="text-xs font-medium text-zinc-600 dark:text-zinc-400">
                    Assign to Field Staff (Optional)
                  </label>
                  <label className="flex items-center gap-1.5 cursor-pointer text-zinc-600 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-200 text-[11px] font-medium">
                    <input
                      type="checkbox"
                      checked={showAllStaff}
                      onChange={handleToggleShowAllStaff}
                      className="rounded border-zinc-300 dark:border-zinc-600 text-zinc-900"
                    />
                    <span>Show all staff</span>
                  </label>
                </div>

                <select
                  value={selectedStaffId}
                  onChange={(e) => setSelectedStaffId(e.target.value)}
                  className={inputClass}
                >
                  <option value="">Leave in Department Queue (Unassigned)</option>
                  {deptStaffList.map((s) => (
                    <option key={s.id} value={s.id}>
                      {s.fullName} ({s.departmentName || s.role.replace('ROLE_', '')})
                    </option>
                  ))}
                </select>

                {!showAllStaff && deptStaffList.length === 0 && (
                  <p className="text-[11px] text-amber-700 dark:text-amber-400 bg-amber-500/10 p-2 rounded-lg border border-amber-500/20">
                    No field staff registered in this department. Select <strong>Show all staff</strong> above or leave in the department queue.
                  </p>
                )}
              </div>

              <div>
                <label className="block text-xs font-medium text-zinc-600 dark:text-zinc-400 mb-1">
                  Internal Triage Notes
                </label>
                <input
                  type="text"
                  placeholder="e.g. High priority zone 4 dispatch"
                  value={assignNotes}
                  onChange={(e) => setAssignNotes(e.target.value)}
                  className={inputClass}
                />
              </div>

              <div className="flex items-center justify-end gap-2 pt-3 border-t border-zinc-100 dark:border-white/[0.06]">
                <button
                  type="button"
                  onClick={() => setAssignIssue(null)}
                  className="px-3 py-1.5 text-xs text-zinc-600 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-100 cursor-pointer"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={assigning}
                  className="px-4 py-1.5 bg-zinc-900 hover:bg-zinc-800 dark:bg-zinc-100 dark:hover:bg-white text-white dark:text-zinc-950 rounded-lg text-xs font-medium transition-colors disabled:opacity-50 cursor-pointer"
                >
                  {assigning ? 'Routing...' : 'Confirm Assignment'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Appoint Registered User as Staff Modal */}
      {showAddStaffModal && (
        <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white dark:bg-[#111215] rounded-xl max-w-lg w-full p-6 shadow-xl border border-zinc-200/80 dark:border-white/[0.08] space-y-4">
            <div className="flex items-center justify-between pb-3 border-b border-zinc-100 dark:border-white/[0.06]">
              <div>
                <h3 className="text-sm font-semibold text-zinc-900 dark:text-zinc-100">
                  Appoint Staff Member
                </h3>
                <p className="text-xs text-zinc-500 dark:text-zinc-400 mt-0.5">
                  Appoint a registered resident to a municipal department.
                </p>
              </div>
              <button
                type="button"
                onClick={() => setShowAddStaffModal(false)}
                className="text-zinc-400 hover:text-zinc-700 dark:hover:text-zinc-200 p-1 rounded cursor-pointer"
                aria-label="Close"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleAddStaffMember} className="space-y-4">
              <div>
                <label className="block text-xs font-medium text-zinc-600 dark:text-zinc-400 mb-1">
                  Search Registered Citizens
                </label>
                <input
                  type="text"
                  placeholder="Name, email, or phone..."
                  value={userSearchQuery}
                  onChange={(e) => setUserSearchQuery(e.target.value)}
                  className={inputClass}
                />
              </div>

              <div>
                <label className="block text-xs font-medium text-zinc-600 dark:text-zinc-400 mb-1">
                  Select Registered Citizen * ({filteredResidentsToAdd.length} eligible)
                </label>
                <select
                  required
                  value={selectedUserIdToAdd}
                  onChange={(e) => setSelectedUserIdToAdd(e.target.value)}
                  className={inputClass}
                >
                  <option value="">Choose a registered citizen</option>
                  {filteredResidentsToAdd.map((u) => (
                    <option key={u.id} value={u.id}>
                      {u.fullName} — {u.email} {u.phoneNumber ? `(${u.phoneNumber})` : ''}
                    </option>
                  ))}
                </select>

                {registeredResidents.length === 0 ? (
                  <p className="mt-2 text-[11px] text-amber-700 dark:text-amber-400 bg-amber-500/10 p-2.5 rounded-lg border border-amber-500/20">
                    No unassigned registered citizens found. Users must register first before being appointed to staff.
                  </p>
                ) : filteredResidentsToAdd.length === 0 ? (
                  <p className="mt-1 text-[11px] text-zinc-500">
                    No registered citizens match your search.
                  </p>
                ) : null}
              </div>

              <div>
                <label className="block text-xs font-medium text-zinc-600 dark:text-zinc-400 mb-1">
                  Assign to Municipal Department *
                </label>
                <select
                  required
                  value={selectedDeptIdForStaff}
                  onChange={(e) => setSelectedDeptIdForStaff(e.target.value)}
                  className={inputClass}
                >
                  <option value="">Select Department</option>
                  {departments.map((d) => (
                    <option key={d.id} value={d.id}>
                      {d.name} ({d.code})
                    </option>
                  ))}
                </select>
              </div>

              {selectedUserIdToAdd &&
                (() => {
                  const selectedUser = registeredResidents.find(
                    (u) => u.id.toString() === selectedUserIdToAdd.toString()
                  );
                  const targetDept = departments.find(
                    (d) => d.id.toString() === selectedDeptIdForStaff.toString()
                  );
                  if (!selectedUser) return null;
                  return (
                    <div className="p-3 bg-zinc-50 dark:bg-white/[0.03] border border-zinc-200/70 dark:border-white/[0.06] rounded-lg space-y-1 text-xs">
                      <div className="font-medium text-zinc-900 dark:text-zinc-100">
                        {selectedUser.fullName}
                      </div>
                      <div className="text-zinc-500 dark:text-zinc-400 font-mono text-[11px]">
                        {selectedUser.email}
                      </div>
                      <div className="pt-2 border-t border-zinc-200/60 dark:border-white/[0.06] flex items-center justify-between text-[11px]">
                        <span className="text-zinc-500 dark:text-zinc-400">Assigned Role</span>
                        <span className="font-medium text-zinc-900 dark:text-zinc-100">
                          Staff · {targetDept ? targetDept.name : 'Select Department'}
                        </span>
                      </div>
                    </div>
                  );
                })()}

              <div className="flex items-center justify-end gap-2 pt-3 border-t border-zinc-100 dark:border-white/[0.06]">
                <button
                  type="button"
                  onClick={() => setShowAddStaffModal(false)}
                  className="px-3 py-1.5 text-xs text-zinc-600 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-100 cursor-pointer"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={!selectedUserIdToAdd || !selectedDeptIdForStaff || addingStaff}
                  className="px-4 py-1.5 bg-zinc-900 hover:bg-zinc-800 dark:bg-zinc-100 dark:hover:bg-white text-white dark:text-zinc-950 rounded-lg text-xs font-medium transition-colors disabled:opacity-50 cursor-pointer"
                >
                  {addingStaff ? 'Appointing...' : 'Appoint Staff'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Admin Hard Delete Confirmation */}
      <AdminDeleteIssueModal
        issue={deleteTargetIssue}
        onClose={() => setDeleteTargetIssue(null)}
        onDeleted={(res) => {
          setUnassignedIssues((prev) => prev.filter((i) => i.id !== res.issueId));
        }}
      />
    </div>
  );
};

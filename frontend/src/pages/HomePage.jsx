import React, { useState, useEffect, useMemo } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { issueApi } from '../api/issueApi';
import { metadataApi } from '../api/metadataApi';
import { IssueCard } from '../components/IssueCard';
import { IssueMap, BENGALURU_CENTER } from '../components/IssueMap';
import { TimeframeFilterBar } from '../components/TimeframeFilterBar';
import {
  filterByTimeframe,
  groupItemsByTimeframe,
  getTimeframeCounts,
  TIMEFRAME_SECTIONS,
} from '../utils/dateGrouping';
import {
  Search,
  Map,
  MapPin,
  LayoutGrid,
  Plus,
  RefreshCw,
  PanelRightOpen,
  X,
  CheckCircle2,
  ChevronDown,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useChat } from '../context/ChatContext';

export const HomePage = () => {
  const { user, isAuthenticated, isResident, isAdmin, isStaff } = useAuth();
  const { setIsChatOpen } = useChat();
  const [searchParams] = useSearchParams();

  const [issues, setIssues] = useState([]);
  const [categories, setCategories] = useState([]);
  const [departments, setDepartments] = useState([]);
  const [loading, setLoading] = useState(true);

  const [timeframe, setTimeframe] = useState('week');
  const [sectionMode, setSectionMode] = useState('all'); // 'all' | 'overdue'
  const [isGroupedByTime, setIsGroupedByTime] = useState(true);
  const [jurisdictionFilter, setJurisdictionFilter] = useState('ALL');
  const [searchQuery, setSearchQuery] = useState('');
  const [viewMode, setViewMode] = useState(
    searchParams.get('view') === 'map' ? 'map' : 'feed'
  );

  useEffect(() => {
    if (searchParams.get('view') === 'map') {
      setViewMode('map');
    }
  }, [searchParams]);

  const rawLat = searchParams.get('lat');
  const rawLng = searchParams.get('lng');
  const parsedLat = rawLat !== null ? parseFloat(rawLat) : NaN;
  const parsedLng = rawLng !== null ? parseFloat(rawLng) : NaN;
  const targetLat = Number.isFinite(parsedLat) ? parsedLat : BENGALURU_CENTER[0];
  const targetLng = Number.isFinite(parsedLng) ? parsedLng : BENGALURU_CENTER[1];
  const currentMapCenter = useMemo(
    () => [targetLat, targetLng],
    [targetLat, targetLng]
  );

  useEffect(() => {
    const fetchMetadata = async () => {
      try {
        const [cats, depts] = await Promise.all([
          metadataApi.getCategories(),
          metadataApi.getDepartments(),
        ]);
        setCategories(cats || []);
        setDepartments(depts || []);
      } catch (err) {
        console.error('Failed to load filter metadata:', err);
      }
    };
    fetchMetadata();
  }, []);

  const fetchIssues = async () => {
    setLoading(true);
    try {
      const params = { size: 100 };
      if (isStaff && user?.departmentId) {
        params.departmentId = user.departmentId;
      }
      const data = await issueApi.searchIssues(params);
      setIssues(data.content || []);
    } catch (err) {
      console.error('Failed to fetch issues:', err);
      setIssues([]);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchIssues();
    const handleRemoteUpdate = () => fetchIssues();
    window.addEventListener('cityreporter:ticket-updated', handleRemoteUpdate);
    return () => window.removeEventListener('cityreporter:ticket-updated', handleRemoteUpdate);
  }, [isStaff, user?.departmentId]);

  const visibleCategories = useMemo(() => {
    if (!isStaff || !user?.departmentId) return categories;
    return categories.filter(
      (c) => (c.departmentId ?? c.department?.id) === user.departmentId
    );
  }, [categories, isStaff, user?.departmentId]);

  const jurisdictionFiltered = useMemo(() => {
    if (jurisdictionFilter === 'ALL') return issues;
    if (jurisdictionFilter.startsWith('dept:')) {
      const deptId = Number(jurisdictionFilter.replace('dept:', ''));
      return issues.filter((i) => i.departmentId === deptId);
    }
    if (jurisdictionFilter.startsWith('cat:')) {
      const catId = Number(jurisdictionFilter.replace('cat:', ''));
      return issues.filter((i) => i.categoryId === catId);
    }
    return issues;
  }, [issues, jurisdictionFilter]);

  const searchFiltered = useMemo(() => {
    if (!searchQuery.trim()) return jurisdictionFiltered;
    const q = searchQuery.toLowerCase().trim();
    return jurisdictionFiltered.filter(
      (i) =>
        (i.title && i.title.toLowerCase().includes(q)) ||
        (i.trackingNumber && i.trackingNumber.toLowerCase().includes(q)) ||
        (i.description && i.description.toLowerCase().includes(q)) ||
        (i.addressText && i.addressText.toLowerCase().includes(q)) ||
        (i.categoryName && i.categoryName.toLowerCase().includes(q)) ||
        (i.departmentName && i.departmentName.toLowerCase().includes(q))
    );
  }, [jurisdictionFiltered, searchQuery]);

  const timeframeCounts = useMemo(
    () => getTimeframeCounts(searchFiltered),
    [searchFiltered]
  );

  const timeframeIssues = useMemo(
    () => filterByTimeframe(searchFiltered, timeframe),
    [searchFiltered, timeframe]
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

  const handleResetFilters = () => {
    setTimeframe('week');
    setSectionMode('all');
    setJurisdictionFilter('ALL');
    setSearchQuery('');
  };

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

  const isFilterActive =
    jurisdictionFilter !== 'ALL' ||
    searchQuery.trim() !== '' ||
    timeframe !== 'week' ||
    sectionMode !== 'all';

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-7 space-y-6">
      {/* Minimal Page Header */}
      <header className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 pb-5 border-b border-zinc-200/70 dark:border-white/[0.06]">
        <div>
          <h1 className="text-xl sm:text-2xl font-semibold tracking-tight text-zinc-950 dark:text-zinc-50">
            {isStaff && user?.departmentName ? `${user.departmentName} Grievances` : 'Public Grievances'}
          </h1>
          <p className="text-xs sm:text-sm text-zinc-500 dark:text-zinc-400 mt-1">
            {isStaff && user?.departmentName
              ? `Showing civic issues routed to ${user.departmentName}. Monitor timelines and active field repairs.`
              : 'Monitor municipal issues, resolution timelines, and active field repairs across Bengaluru.'}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2 shrink-0">
          {(!isAuthenticated || isResident) && (
            <Link
              to={isAuthenticated ? '/report-issue' : '/login'}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-zinc-900 hover:bg-zinc-800 dark:bg-zinc-100 dark:hover:bg-white text-white dark:text-zinc-950 font-medium text-xs transition-colors cursor-pointer"
            >
              <Plus className="w-3.5 h-3.5" />
              <span>Report Issue</span>
            </Link>
          )}

          {!isAdmin && !isStaff && (
            <button
              type="button"
              onClick={() => setIsChatOpen(true)}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-white dark:bg-[#111215] hover:bg-zinc-50 dark:hover:bg-white/[0.05] text-zinc-800 dark:text-zinc-200 border border-zinc-200/80 dark:border-white/[0.08] font-medium text-xs transition-colors cursor-pointer"
            >
              <PanelRightOpen className="w-3.5 h-3.5 text-zinc-500 dark:text-zinc-400" />
              <span>Civic Copilot</span>
            </button>
          )}
        </div>
      </header>

      {/* Filters & View Toolbar */}
      <div className="space-y-3">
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
          onToggleOverdue={(isOverdue) =>
            setSectionMode(isOverdue ? 'overdue' : 'all')
          }
          overdueCount={overdueInTimeframe.length}
        />

        <div className="flex flex-col sm:flex-row items-stretch sm:items-center justify-between gap-2.5">
          <div className="flex flex-1 flex-wrap items-center gap-2">
            {/* Search Input */}
            <div className="relative flex-1 min-w-[200px] max-w-md">
              <Search className="w-3.5 h-3.5 text-zinc-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
              <input
                type="text"
                placeholder="Search issues, location, or tracking #..."
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                className="w-full pl-8 pr-7 py-1.5 rounded-lg border border-zinc-200/80 dark:border-white/[0.08] bg-white dark:bg-[#111215] text-xs text-zinc-900 dark:text-zinc-100 placeholder-zinc-400 focus:outline-none focus:border-zinc-400 dark:focus:border-white/[0.2]"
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

            {/* Category / Department Select */}
            <div className="relative min-w-[190px]">
              <select
                value={jurisdictionFilter}
                onChange={(e) => setJurisdictionFilter(e.target.value)}
                className="w-full appearance-none pl-3 pr-7 py-1.5 rounded-lg border border-zinc-200/80 dark:border-white/[0.08] bg-white dark:bg-[#111215] text-xs font-medium text-zinc-700 dark:text-zinc-300 focus:outline-none focus:border-zinc-400 dark:focus:border-white/[0.2] cursor-pointer"
              >
                <option value="ALL">
                  {isStaff ? `All ${user?.departmentName || 'Department'} Categories` : 'All Categories & Depts'}
                </option>
                <optgroup label="Categories">
                  {visibleCategories.map((c) => (
                    <option key={`cat-${c.id}`} value={`cat:${c.id}`}>
                      {c.name}
                    </option>
                  ))}
                </optgroup>
                {!isStaff && (
                  <optgroup label="Departments">
                    {departments.map((d) => (
                      <option key={`dept-${d.id}`} value={`dept:${d.id}`}>
                        {d.name} ({d.code})
                      </option>
                    ))}
                  </optgroup>
                )}
              </select>
              <ChevronDown className="w-3.5 h-3.5 text-zinc-400 absolute right-2.5 top-1/2 -translate-y-1/2 pointer-events-none" />
            </div>

            {isFilterActive && (
              <button
                type="button"
                onClick={handleResetFilters}
                className="px-2 py-1 text-xs font-medium text-zinc-500 hover:text-zinc-900 dark:text-zinc-400 dark:hover:text-zinc-100 cursor-pointer"
              >
                Reset
              </button>
            )}
          </div>

          <div className="flex items-center justify-between sm:justify-end gap-3 shrink-0">
            <span className="text-[11px] font-mono text-zinc-400 dark:text-zinc-500 tabular-nums">
              {displayIssues.length} {displayIssues.length === 1 ? 'issue' : 'issues'}
            </span>

            <div className="inline-flex p-0.5 bg-zinc-100/80 dark:bg-white/[0.04] rounded-lg border border-zinc-200/70 dark:border-white/[0.06]">
              <button
                type="button"
                onClick={() => setViewMode('feed')}
                className={`p-1.5 rounded-md transition-colors cursor-pointer ${
                  viewMode === 'feed'
                    ? 'bg-white dark:bg-white/[0.1] text-zinc-950 dark:text-white shadow-2xs'
                    : 'text-zinc-500 hover:text-zinc-900 dark:hover:text-zinc-200'
                }`}
                title="Grid View"
                aria-label="Grid View"
              >
                <LayoutGrid className="w-3.5 h-3.5" />
              </button>
              <button
                type="button"
                onClick={() => setViewMode('map')}
                className={`p-1.5 rounded-md transition-colors cursor-pointer ${
                  viewMode === 'map'
                    ? 'bg-white dark:bg-white/[0.1] text-zinc-950 dark:text-white shadow-2xs'
                    : 'text-zinc-500 hover:text-zinc-900 dark:hover:text-zinc-200'
                }`}
                title="Map View"
                aria-label="Map View"
              >
                <Map className="w-3.5 h-3.5" />
              </button>
            </div>
          </div>
        </div>
      </div>

      {/* Subtle Overdue Filter Notice */}
      {sectionMode === 'overdue' && (
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 px-3.5 py-2.5 rounded-xl bg-rose-500/[0.06] border border-rose-500/20 text-xs">
          <div className="flex items-center gap-2 text-rose-700 dark:text-rose-300">
            <span className="w-1.5 h-1.5 rounded-full bg-rose-500 shrink-0" />
            <span className="font-medium">
              Showing {overdueInTimeframe.length} overdue {overdueInTimeframe.length === 1 ? 'issue' : 'issues'} in {timeframeLabel}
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

      {/* Main Content */}
      {loading ? (
        <div className="py-20 flex flex-col items-center justify-center text-zinc-400">
          <RefreshCw className="w-5 h-5 animate-spin mb-2" />
          <p className="text-xs font-medium">Loading issues...</p>
        </div>
      ) : viewMode === 'map' ? (
        <div className="space-y-3">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 text-xs text-zinc-500 dark:text-zinc-400">
            <div className="flex items-center gap-1.5">
              <MapPin className="w-3.5 h-3.5 shrink-0" />
              <span>
                {displayIssues.length > 0 ? (
                  <>
                    Showing <strong className="text-zinc-900 dark:text-zinc-100 font-medium">{displayIssues.length}</strong> issue pins ({timeframeLabel})
                  </>
                ) : (
                  <>
                    No issues in <strong className="text-zinc-900 dark:text-zinc-100 font-medium">{timeframeLabel}</strong> matching this filter.
                  </>
                )}
              </span>
            </div>
            {displayIssues.length === 0 && (
              <button
                type="button"
                onClick={handleResetFilters}
                className="font-medium text-zinc-900 dark:text-zinc-100 hover:underline cursor-pointer"
              >
                Reset filters ({issues.length} total)
              </button>
            )}
          </div>
          <IssueMap
            issues={displayIssues}
            height="560px"
            center={currentMapCenter}
            zoom={13}
          />
        </div>
      ) : displayIssues.length === 0 ? (
        <div className="bg-white dark:bg-[#111215] rounded-xl border border-zinc-200/80 dark:border-white/[0.08] p-10 text-center max-w-md mx-auto">
          <CheckCircle2 className="w-7 h-7 text-zinc-400 dark:text-zinc-500 mx-auto mb-2.5" />
          <h3 className="text-sm font-semibold text-zinc-900 dark:text-zinc-100 mb-1">
            {sectionMode === 'overdue'
              ? `No overdue issues in ${timeframeLabel}`
              : `No issues found in ${timeframeLabel}`}
          </h3>
          <p className="text-xs text-zinc-500 dark:text-zinc-400 mb-4">
            {sectionMode === 'overdue'
              ? 'All active reports in this window are within their SLA limits.'
              : 'No civic reports match the current timeframe or filter.'}
          </p>
          <button
            type="button"
            onClick={handleResetFilters}
            className="px-3.5 py-1.5 bg-zinc-100 dark:bg-white/[0.06] hover:bg-zinc-200 dark:hover:bg-white/[0.1] text-zinc-800 dark:text-zinc-200 font-medium text-xs rounded-lg transition-colors cursor-pointer"
          >
            Reset filters
          </button>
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

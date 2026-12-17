import React from 'react';
import { Calendar, ChevronDown } from 'lucide-react';

/**
 * Minimal timeframe selector supporting both horizontal segmented tabs (`variant="pills"`)
 * and compact dropdown (`variant="dropdown"`), with optional overdue and grouping toggles.
 */
export const TimeframeFilterBar = ({
  activeTimeframe = 'all',
  onChangeTimeframe,
  counts = {},
  showYear = true,
  allowGrouping = true,
  isGrouped = false,
  onToggleGrouping,
  showOverdueToggle = false,
  isOverdueOnly = false,
  onToggleOverdue,
  overdueCount,
  variant = 'pills',
}) => {
  const options = [
    { id: 'today', label: 'Today', count: counts.today },
    { id: 'week', label: 'This Week', count: counts.week },
    { id: 'month', label: 'This Month', count: counts.month },
    ...(showYear ? [{ id: 'year', label: 'This Year', count: counts.year }] : []),
    { id: 'all', label: 'All Time', count: counts.all },
  ];

  if (variant === 'dropdown') {
    return (
      <div className="flex flex-wrap items-center gap-2">
        <div className="relative inline-flex items-center">
          <Calendar className="w-3.5 h-3.5 text-zinc-400 absolute left-3 pointer-events-none" />
          <select
            value={activeTimeframe}
            onChange={(e) => onChangeTimeframe && onChangeTimeframe(e.target.value)}
            className="appearance-none pl-8 pr-7 py-1.5 bg-white dark:bg-[#111215] border border-zinc-200/80 dark:border-white/[0.08] rounded-lg text-xs font-medium text-zinc-800 dark:text-zinc-200 hover:border-zinc-300 dark:hover:border-white/[0.16] focus:outline-none cursor-pointer transition-colors"
            aria-label="Filter by timeframe"
          >
            {options.map((opt) => (
              <option key={opt.id} value={opt.id} className="bg-white dark:bg-[#111215]">
                {opt.label} {typeof opt.count === 'number' ? `(${opt.count})` : ''}
              </option>
            ))}
          </select>
          <ChevronDown className="w-3.5 h-3.5 text-zinc-400 absolute right-2 pointer-events-none" />
        </div>

        {showOverdueToggle && onToggleOverdue && (
          <button
            type="button"
            onClick={() => onToggleOverdue(!isOverdueOnly)}
            className={`inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg text-xs font-medium border transition-colors cursor-pointer ${
              isOverdueOnly
                ? 'bg-rose-500/10 text-rose-700 dark:text-rose-300 border-rose-500/30'
                : 'bg-white dark:bg-[#111215] text-zinc-600 dark:text-zinc-400 border-zinc-200/80 dark:border-white/[0.08] hover:text-zinc-900 dark:hover:text-zinc-200'
            }`}
          >
            <span className={`w-1.5 h-1.5 rounded-full ${isOverdueOnly || overdueCount > 0 ? 'bg-rose-500' : 'bg-zinc-400'}`} />
            <span>Overdue</span>
            {typeof overdueCount === 'number' && (
              <span className="text-[11px] tabular-nums opacity-75">{overdueCount}</span>
            )}
          </button>
        )}

        {allowGrouping && onToggleGrouping && (
          <button
            type="button"
            onClick={() => onToggleGrouping(!isGrouped)}
            className={`inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg text-xs font-medium border transition-colors cursor-pointer ${
              isGrouped
                ? 'bg-zinc-900 dark:bg-zinc-100 text-white dark:text-zinc-950 border-zinc-900 dark:border-zinc-100'
                : 'bg-white dark:bg-[#111215] text-zinc-600 dark:text-zinc-400 border-zinc-200/80 dark:border-white/[0.08] hover:text-zinc-900 dark:hover:text-zinc-200'
            }`}
          >
            <span>Grouped</span>
          </button>
        )}
      </div>
    );
  }

  return (
    <div className="flex flex-wrap items-center justify-between gap-2.5">
      {/* Segmented Timeframe Switcher */}
      <div className="inline-flex flex-wrap items-center p-0.5 bg-zinc-100/80 dark:bg-white/[0.04] border border-zinc-200/70 dark:border-white/[0.06] rounded-lg gap-0.5">
        {options.map((opt) => {
          const isActive = activeTimeframe === opt.id;
          const hasCount = typeof opt.count === 'number';

          return (
            <button
              key={opt.id}
              type="button"
              onClick={() => onChangeTimeframe && onChangeTimeframe(opt.id)}
              className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-md text-xs font-medium transition-colors cursor-pointer ${
                isActive
                  ? 'bg-white dark:bg-white/[0.1] text-zinc-950 dark:text-zinc-50 shadow-2xs'
                  : 'text-zinc-600 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-200'
              }`}
            >
              <span>{opt.label}</span>
              {hasCount && (
                <span className="text-[11px] tabular-nums text-zinc-400 dark:text-zinc-500">
                  {opt.count}
                </span>
              )}
            </button>
          );
        })}
      </div>

      {/* Right Secondary Toggles */}
      {(showOverdueToggle || (allowGrouping && onToggleGrouping)) && (
        <div className="flex items-center gap-2">
          {showOverdueToggle && onToggleOverdue && (
            <button
              type="button"
              onClick={() => onToggleOverdue(!isOverdueOnly)}
              className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-lg text-xs font-medium border transition-colors cursor-pointer ${
                isOverdueOnly
                  ? 'bg-rose-500/10 text-rose-700 dark:text-rose-300 border-rose-500/30'
                  : 'bg-white dark:bg-[#111215] text-zinc-600 dark:text-zinc-400 border-zinc-200/80 dark:border-white/[0.08] hover:text-zinc-900 dark:hover:text-zinc-200'
              }`}
            >
              <span className={`w-1.5 h-1.5 rounded-full ${isOverdueOnly || overdueCount > 0 ? 'bg-rose-500' : 'bg-zinc-400'}`} />
              <span>Overdue</span>
              {typeof overdueCount === 'number' && (
                <span className="text-[11px] tabular-nums opacity-75">{overdueCount}</span>
              )}
            </button>
          )}

          {allowGrouping && onToggleGrouping && (
            <button
              type="button"
              onClick={() => onToggleGrouping(!isGrouped)}
              className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-lg text-xs font-medium border transition-colors cursor-pointer ${
                isGrouped
                  ? 'bg-zinc-900 dark:bg-zinc-100 text-white dark:text-zinc-950 border-zinc-900 dark:border-zinc-100'
                  : 'bg-white dark:bg-[#111215] text-zinc-600 dark:text-zinc-400 border-zinc-200/80 dark:border-white/[0.08] hover:text-zinc-900 dark:hover:text-zinc-200'
              }`}
            >
              <span>Group by time</span>
            </button>
          )}
        </div>
      )}
    </div>
  );
};

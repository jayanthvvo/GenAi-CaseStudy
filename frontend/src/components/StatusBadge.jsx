import React from 'react';

const STATUS_CONFIG = {
  REPORTED: {
    label: 'Reported',
    dot: 'bg-blue-500',
  },
  UNDER_REVIEW: {
    label: 'Under Review',
    dot: 'bg-violet-500',
  },
  ASSIGNED: {
    label: 'Assigned',
    dot: 'bg-indigo-500',
  },
  IN_PROGRESS: {
    label: 'In Progress',
    dot: 'bg-amber-500',
  },
  ON_HOLD: {
    label: 'On Hold',
    dot: 'bg-orange-500',
  },
  RESOLVED: {
    label: 'Resolved',
    dot: 'bg-emerald-500',
  },
  CLOSED: {
    label: 'Closed',
    dot: 'bg-zinc-400',
  },
  REJECTED: {
    label: 'Rejected',
    dot: 'bg-rose-500',
  },
  REOPENED: {
    label: 'Reopened',
    dot: 'bg-rose-500',
  },
};

export const StatusBadge = ({ status, size = 'sm' }) => {
  const config = STATUS_CONFIG[status] || {
    label: status || 'Unknown',
    dot: 'bg-zinc-400',
  };

  const isSmall = size === 'sm';

  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-md font-medium border border-zinc-200/80 dark:border-white/[0.08] bg-zinc-50 dark:bg-white/[0.04] text-zinc-700 dark:text-zinc-300 ${
        isSmall ? 'px-2 py-0.5 text-[11px]' : 'px-2.5 py-1 text-xs'
      }`}
    >
      <span className={`w-1.5 h-1.5 rounded-full shrink-0 ${config.dot}`} />
      <span>{config.label}</span>
    </span>
  );
};

import React from 'react';

const PRIORITY_CONFIG = {
  LOW: {
    label: 'Low',
    dot: 'bg-zinc-400',
    text: 'text-zinc-600 dark:text-zinc-400',
  },
  MEDIUM: {
    label: 'Medium',
    dot: 'bg-blue-500',
    text: 'text-zinc-700 dark:text-zinc-300',
  },
  HIGH: {
    label: 'High',
    dot: 'bg-amber-500',
    text: 'text-amber-700 dark:text-amber-400',
  },
  CRITICAL: {
    label: 'Critical',
    dot: 'bg-rose-500',
    text: 'text-rose-600 dark:text-rose-400 font-semibold',
  },
};

export const PriorityBadge = ({ priority }) => {
  const config = PRIORITY_CONFIG[priority] || {
    label: priority || 'Normal',
    dot: 'bg-zinc-400',
    text: 'text-zinc-600 dark:text-zinc-400',
  };

  return (
    <span
      className={`inline-flex items-center gap-1.5 text-[11px] font-medium ${config.text}`}
    >
      <span className={`w-1.5 h-1.5 rounded-full shrink-0 ${config.dot}`} />
      <span>{config.label}</span>
    </span>
  );
};

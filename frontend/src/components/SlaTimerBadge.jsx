import React from 'react';
import { Clock, AlertTriangle, CheckCircle2 } from 'lucide-react';

export const SlaTimerBadge = ({ isOverdue, remainingHours, slaDeadline, status }) => {
  if (status === 'RESOLVED' || status === 'CLOSED' || status === 'REJECTED') {
    return (
      <span className="inline-flex items-center gap-1 text-[11px] font-medium text-emerald-600 dark:text-emerald-400">
        <CheckCircle2 className="w-3 h-3 shrink-0" />
        <span>SLA met</span>
      </span>
    );
  }

  let computedHours = remainingHours;
  if (computedHours == null && slaDeadline) {
    const deadlineMs = new Date(slaDeadline).getTime();
    if (Number.isFinite(deadlineMs)) {
      computedHours = Math.ceil((deadlineMs - Date.now()) / 3600000);
    }
  }

  if (isOverdue || (computedHours != null && computedHours <= 0)) {
    return (
      <span className="inline-flex items-center gap-1 text-[11px] font-medium text-rose-600 dark:text-rose-400">
        <AlertTriangle className="w-3 h-3 shrink-0" />
        <span>Overdue</span>
      </span>
    );
  }

  if (computedHours != null) {
    const isUrgent = computedHours <= 4;
    return (
      <span
        className={`inline-flex items-center gap-1 text-[11px] font-medium ${
          isUrgent
            ? 'text-amber-600 dark:text-amber-400'
            : 'text-zinc-500 dark:text-zinc-400'
        }`}
      >
        <Clock className="w-3 h-3 shrink-0" />
        <span>{computedHours > 0 ? `${computedHours}h left` : 'Due soon'}</span>
      </span>
    );
  }

  return (
    <span className="inline-flex items-center gap-1 text-[11px] font-medium text-zinc-500 dark:text-zinc-400">
      <Clock className="w-3 h-3 shrink-0" />
      <span>Within SLA</span>
    </span>
  );
};

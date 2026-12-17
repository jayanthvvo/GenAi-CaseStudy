import React from 'react';
import { StatusBadge } from './StatusBadge';
import { GitCommit, Calendar, User } from 'lucide-react';

export const StatusTimeline = ({ timeline = [] }) => {
  if (!timeline || timeline.length === 0) {
    return (
      <div className="bg-white dark:bg-slate-900 rounded-2xl border border-slate-200 dark:border-slate-800 p-6 text-center text-xs text-slate-400 dark:text-slate-500">
        No lifecycle events recorded yet.
      </div>
    );
  }

  return (
    <div className="bg-white dark:bg-slate-900 rounded-2xl border border-slate-200 dark:border-slate-800 p-6 shadow-sm">
      <h3 className="text-base font-bold text-slate-900 dark:text-slate-100 mb-6 flex items-center gap-2">
        <GitCommit className="w-5 h-5 text-indigo-600 dark:text-indigo-400" />
        Status Lifecycle & Audit History
      </h3>

      <div className="relative pl-6 space-y-6 before:absolute before:left-2.5 before:top-2 before:bottom-2 before:w-0.5 before:bg-slate-200 dark:before:bg-slate-700">
        {timeline.map((event, idx) => (
          <div key={event.id || idx} className="relative group">
            {/* Timeline node circle */}
            <div className="absolute -left-6 top-1 w-5 h-5 rounded-full border-4 border-white dark:border-slate-900 bg-indigo-600 shadow-sm"></div>

            <div className="bg-slate-50 dark:bg-slate-800/60 border border-slate-100 dark:border-slate-700/60 rounded-xl p-4 transition hover:bg-slate-100/60 dark:hover:bg-slate-800">
              <div className="flex flex-wrap items-center justify-between gap-2 mb-2">
                <div className="flex items-center gap-2">
                  {event.fromStatus && (
                    <>
                      <StatusBadge status={event.fromStatus} />
                      <span className="text-xs text-slate-400 dark:text-slate-500">&rarr;</span>
                    </>
                  )}
                  <StatusBadge status={event.toStatus} />
                </div>

                <div className="flex items-center gap-1.5 text-xs text-slate-400 dark:text-slate-500">
                  <Calendar className="w-3.5 h-3.5" />
                  <span>
                    {new Date(event.timestamp).toLocaleDateString()} {new Date(event.timestamp).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
                  </span>
                </div>
              </div>

              {event.reasonNote && (
                <p className="text-xs text-slate-700 dark:text-slate-200 font-medium mb-2 bg-white dark:bg-slate-900 px-3 py-2 rounded-lg border border-slate-200/60 dark:border-slate-700/60">
                  {event.reasonNote}
                </p>
              )}

              <div className="flex items-center gap-1.5 text-[11px] text-slate-500 dark:text-slate-400">
                <User className="w-3 h-3 text-slate-400 dark:text-slate-500" />
                <span>Changed by: <strong className="text-slate-700 dark:text-slate-200">{event.changedByName || 'System'}</strong></span>
              </div>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
};

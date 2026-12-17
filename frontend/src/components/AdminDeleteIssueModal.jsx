import React, { useState, useEffect } from 'react';
import { adminApi } from '../api/adminApi';
import { StatusBadge } from './StatusBadge';
import { showToast } from './ToastContainer';
import { AlertTriangle, Trash2, X } from 'lucide-react';

export const AdminDeleteIssueModal = ({ issue, onClose, onDeleted }) => {
  const [reason, setReason] = useState('');
  const [deleting, setDeleting] = useState(false);
  const [error, setError] = useState(null);

  useEffect(() => {
    setReason('');
    setDeleting(false);
    setError(null);
  }, [issue?.id]);

  if (!issue) {
    return null;
  }

  const assignedStaffName = issue.assignedStaffName;
  const isInWork =
    issue.status === 'IN_PROGRESS' ||
    issue.status === 'ON_HOLD' ||
    issue.status === 'ASSIGNED' ||
    issue.status === 'REOPENED' ||
    Boolean(issue.assignedStaffId || assignedStaffName);

  const handleConfirmDelete = async (e) => {
    e.preventDefault();
    if (!issue.id || deleting) return;

    try {
      setDeleting(true);
      setError(null);
      const data = await adminApi.deleteIssue(issue.id, reason);
      showToast(`Issue ${data?.trackingNumber || issue.trackingNumber} permanently deleted.`);
      window.dispatchEvent(new CustomEvent('cityreporter:ticket-updated'));
      if (onClose) {
        onClose(true, data);
      }
      if (onDeleted) {
        onDeleted(data);
      }
    } catch (err) {
      setError(
        err.response?.data?.message || 'Failed to delete issue permanently. Please try again.'
      );
    } finally {
      setDeleting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-xs flex items-center justify-center p-4">
      <div className="bg-white dark:bg-[#111215] rounded-xl max-w-md w-full p-6 shadow-xl border border-zinc-200/80 dark:border-white/[0.08] space-y-4">
        <form onSubmit={handleConfirmDelete} className="space-y-4">
          <div className="flex items-start justify-between gap-3 pb-3 border-b border-zinc-100 dark:border-white/[0.06]">
            <div className="flex items-center gap-2.5">
              <div className="w-8 h-8 rounded-full bg-rose-500/10 border border-rose-500/20 text-rose-500 flex items-center justify-center shrink-0">
                <Trash2 className="w-4 h-4" />
              </div>
              <div>
                <h3 className="text-sm font-semibold text-zinc-900 dark:text-zinc-100">
                  Permanently Delete Issue
                </h3>
                <p className="text-[11px] font-mono text-zinc-500 dark:text-zinc-400">
                  {issue.trackingNumber}
                </p>
              </div>
            </div>
            <button
              type="button"
              onClick={() => onClose && onClose(false)}
              disabled={deleting}
              className="text-zinc-400 hover:text-zinc-700 dark:hover:text-zinc-200 p-1 rounded cursor-pointer disabled:opacity-50"
              aria-label="Close"
            >
              <X className="w-4 h-4" />
            </button>
          </div>

          <div className="rounded-lg border border-zinc-200/70 dark:border-white/[0.07] bg-zinc-50/70 dark:bg-white/[0.02] p-3 space-y-1.5">
            <div className="flex flex-wrap items-center gap-2">
              {issue.status && <StatusBadge status={issue.status} size="sm" />}
              {issue.departmentName && (
                <span className="text-[11px] text-zinc-500 dark:text-zinc-400">
                  {issue.departmentName}
                </span>
              )}
            </div>
            <p className="text-xs font-medium text-zinc-900 dark:text-zinc-100 line-clamp-2">
              {issue.title}
            </p>
            <p className="text-[11px] text-zinc-500 dark:text-zinc-400">
              Assignee: {assignedStaffName || 'Unassigned'}
            </p>
          </div>

          {isInWork ? (
            <div className="p-3 rounded-lg bg-amber-500/10 border border-amber-500/25 flex items-start gap-2.5 text-xs text-amber-800 dark:text-amber-200">
              <AlertTriangle className="w-4 h-4 shrink-0 text-amber-600 dark:text-amber-400 mt-0.5" />
              <div className="space-y-1">
                <div className="font-semibold">
                  {issue.status === 'IN_PROGRESS'
                    ? 'Warning: Ticket is currently in work (IN_PROGRESS)'
                    : `Warning: Ticket is currently active (${issue.status})`}
                </div>
                <p className="text-[11px] leading-relaxed">
                  {assignedStaffName
                    ? `Assigned to ${assignedStaffName}. Deleting it now will permanently remove the ticket and images everywhere, and notify both the reporter and ${assignedStaffName}.`
                    : 'This ticket is active in the field work queue. Deleting it will permanently erase all records and images and notify the reporting citizen.'}
                </p>
              </div>
            </div>
          ) : (
            <div className="p-3 rounded-lg bg-rose-500/[0.07] border border-rose-500/20 text-[11px] text-rose-700 dark:text-rose-300 leading-relaxed">
              This hard delete cannot be undone. All records and uploaded images will be permanently removed, and the reporting citizen will be notified.
            </div>
          )}

          {error && (
            <div className="p-2.5 rounded-lg bg-rose-500/10 border border-rose-500/25 text-xs text-rose-600 dark:text-rose-300">
              {error}
            </div>
          )}

          <div>
            <label className="block text-xs font-medium text-zinc-600 dark:text-zinc-400 mb-1">
              Reason for deletion (Optional)
            </label>
            <input
              type="text"
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              placeholder="e.g. Duplicate spam submission or resolved offline"
              className="w-full px-3 py-1.5 rounded-lg border border-zinc-200/80 dark:border-white/[0.08] bg-white dark:bg-[#16181d] text-zinc-900 dark:text-zinc-100 placeholder-zinc-400 text-xs focus:outline-none focus:border-zinc-400 dark:focus:border-white/[0.2]"
            />
          </div>

          <div className="flex items-center justify-end gap-2 pt-2 border-t border-zinc-100 dark:border-white/[0.06]">
            <button
              type="button"
              onClick={() => onClose && onClose(false)}
              disabled={deleting}
              className="px-3 py-1.5 text-xs text-zinc-600 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-100 cursor-pointer disabled:opacity-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={deleting}
              className="px-4 py-1.5 rounded-lg bg-rose-600 hover:bg-rose-700 text-white text-xs font-medium transition-colors cursor-pointer disabled:opacity-50 inline-flex items-center gap-1.5"
            >
              <Trash2 className="w-3.5 h-3.5" />
              <span>{deleting ? 'Deleting...' : 'Delete Permanently'}</span>
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};

export default AdminDeleteIssueModal;

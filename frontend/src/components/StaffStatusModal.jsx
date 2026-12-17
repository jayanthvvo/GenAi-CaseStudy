import React, { useState, useEffect } from 'react';
import { workflowApi } from '../api/workflowApi';
import { mediaApi } from '../api/mediaApi';
import { showToast } from './ToastContainer';
import { X } from 'lucide-react';

export const getValidStaffNextStatuses = (status) => {
  switch (status) {
    case 'ASSIGNED':
    case 'ON_HOLD':
    case 'REOPENED':
      return [{ value: 'IN_PROGRESS', label: 'IN_PROGRESS (Crew on site / In work)' }];
    case 'IN_PROGRESS':
      return [
        { value: 'ON_HOLD', label: 'ON_HOLD (Awaiting parts / weather)' },
        { value: 'RESOLVED', label: 'RESOLVED (Work completed with proof)' },
      ];
    default:
      return [];
  }
};

export const StaffStatusModal = ({ issue, onClose, onUpdated }) => {
  const validOptions = issue ? getValidStaffNextStatuses(issue.status) : [];
  const [targetStatus, setTargetStatus] = useState('IN_PROGRESS');
  const [reasonNote, setReasonNote] = useState('');
  const [resolutionNotes, setResolutionNotes] = useState('');
  const [beforeImageKey, setBeforeImageKey] = useState('');
  const [afterImageKey, setAfterImageKey] = useState('');
  const [uploadingBefore, setUploadingBefore] = useState(false);
  const [uploadingAfter, setUploadingAfter] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [modalError, setModalError] = useState(null);

  useEffect(() => {
    if (!issue) return;
    const options = getValidStaffNextStatuses(issue.status);
    setTargetStatus(options[0]?.value || 'IN_PROGRESS');
    setReasonNote('');
    setResolutionNotes('');
    setBeforeImageKey('');
    setAfterImageKey('');
    setUploadingBefore(false);
    setUploadingAfter(false);
    setSubmitting(false);
    setModalError(null);
  }, [issue?.id, issue?.status]);

  if (!issue || validOptions.length === 0) {
    return null;
  }

  const handleFileUpload = async (e, type) => {
    const file = e.target.files[0];
    if (!file) return;

    try {
      setModalError(null);
      if (type === 'before') {
        setUploadingBefore(true);
        const stored = await mediaApi.uploadFile(file);
        setBeforeImageKey(stored.fileKey);
      } else {
        setUploadingAfter(true);
        const stored = await mediaApi.uploadFile(file);
        setAfterImageKey(stored.fileKey);
      }
    } catch (err) {
      setModalError('Image upload failed: ' + err.message);
    } finally {
      if (type === 'before') setUploadingBefore(false);
      else setUploadingAfter(false);
    }
  };

  const handleStatusSubmit = async (e) => {
    e.preventDefault();
    if (submitting) return;
    setModalError(null);

    if (targetStatus === 'RESOLVED') {
      if (!beforeImageKey || !afterImageKey) {
        setModalError('Both Before-fix and After-fix proof photos are mandatory to mark an issue RESOLVED.');
        return;
      }
      if (!resolutionNotes || resolutionNotes.trim().length < 10) {
        setModalError('Resolution notes of at least 10 characters are required.');
        return;
      }
    }

    if (targetStatus === 'ON_HOLD' && !reasonNote.trim()) {
      setModalError('A reason note is required when placing work ON_HOLD.');
      return;
    }

    try {
      setSubmitting(true);
      const updated = await workflowApi.updateStatus(issue.id, {
        targetStatus,
        reasonNote: reasonNote.trim() || undefined,
        resolutionNotes: targetStatus === 'RESOLVED' ? resolutionNotes.trim() : undefined,
        beforeImageKey: targetStatus === 'RESOLVED' ? beforeImageKey : undefined,
        afterImageKey: targetStatus === 'RESOLVED' ? afterImageKey : undefined,
      });

      showToast(`Issue ${issue.trackingNumber} updated to ${targetStatus}.`);
      window.dispatchEvent(new CustomEvent('cityreporter:ticket-updated'));
      if (onUpdated) {
        await onUpdated(updated);
      }
      if (onClose) {
        onClose();
      }
    } catch (err) {
      setModalError(err.response?.data?.message || 'Failed to update status');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-xs flex items-center justify-center p-4">
      <div className="bg-white dark:bg-[#111215] rounded-xl max-w-lg w-full p-6 shadow-xl border border-zinc-200/80 dark:border-white/[0.08] max-h-[90vh] overflow-y-auto">
        <div className="flex items-center justify-between pb-3 border-b border-zinc-100 dark:border-white/[0.06] mb-4">
          <div>
            <h3 className="text-sm font-semibold text-zinc-950 dark:text-zinc-50">
              Update Status · {issue.trackingNumber}
            </h3>
            <p className="text-xs text-zinc-500 dark:text-zinc-400 mt-0.5">{issue.title}</p>
          </div>
          <button
            type="button"
            onClick={() => onClose && onClose()}
            disabled={submitting}
            className="p-1 rounded text-zinc-400 hover:text-zinc-700 dark:hover:text-zinc-200 cursor-pointer disabled:opacity-50"
            aria-label="Close"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {modalError && (
          <div className="mb-4 p-3 rounded-lg bg-rose-500/10 border border-rose-500/20 text-xs text-rose-700 dark:text-rose-300">
            {modalError}
          </div>
        )}

        <form onSubmit={handleStatusSubmit} className="space-y-4">
          <div>
            <label className="block text-xs font-medium text-zinc-600 dark:text-zinc-400 mb-1.5">
              Target Status *
            </label>
            <select
              value={targetStatus}
              onChange={(e) => setTargetStatus(e.target.value)}
              className="w-full px-3 py-2 rounded-lg border border-zinc-200/80 dark:border-white/[0.08] text-xs bg-white dark:bg-[#16181d] text-zinc-900 dark:text-zinc-100 focus:outline-none"
            >
              {validOptions.map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>
          </div>

          {targetStatus === 'ON_HOLD' && (
            <div>
              <label className="block text-xs font-medium text-zinc-600 dark:text-zinc-400 mb-1.5">
                Reason for Hold *
              </label>
              <input
                type="text"
                required
                placeholder="e.g. Awaiting asphalt truck delivery"
                value={reasonNote}
                onChange={(e) => setReasonNote(e.target.value)}
                className="w-full px-3 py-2 rounded-lg border border-zinc-200/80 dark:border-white/[0.08] bg-white dark:bg-[#16181d] text-zinc-900 dark:text-zinc-100 placeholder-zinc-400 text-xs focus:outline-none"
              />
            </div>
          )}

          {targetStatus === 'RESOLVED' && (
            <div className="space-y-4 p-4 rounded-xl bg-zinc-50/70 dark:bg-white/[0.02] border border-zinc-200/70 dark:border-white/[0.06]">
              <h4 className="text-xs font-semibold text-zinc-800 dark:text-zinc-200">
                Resolution Proof
              </h4>

              <div>
                <label className="block text-xs font-medium text-zinc-600 dark:text-zinc-400 mb-1">
                  Resolution Notes * (min 10 characters)
                </label>
                <textarea
                  required
                  rows={2}
                  placeholder="Explain the technical fix applied..."
                  value={resolutionNotes}
                  onChange={(e) => setResolutionNotes(e.target.value)}
                  className="w-full px-3 py-2 rounded-lg border border-zinc-200/80 dark:border-white/[0.08] bg-white dark:bg-[#16181d] text-zinc-900 dark:text-zinc-100 placeholder-zinc-400 text-xs focus:outline-none"
                />
              </div>

              <div>
                <label className="block text-xs font-medium text-zinc-600 dark:text-zinc-400 mb-1">
                  Before-Work Photo Proof *
                </label>
                <input
                  type="file"
                  accept="image/*"
                  onChange={(e) => handleFileUpload(e, 'before')}
                  className="text-xs file:mr-2 file:py-1 file:px-2.5 file:rounded-md file:border-0 file:text-xs file:bg-zinc-200 dark:file:bg-white/10 dark:file:text-zinc-200 text-zinc-700 dark:text-zinc-300"
                />
                {uploadingBefore && <span className="text-[11px] text-zinc-500 block mt-0.5">Uploading...</span>}
                {beforeImageKey && <span className="text-[11px] text-emerald-600 dark:text-emerald-400 block mt-0.5">Before photo attached</span>}
              </div>

              <div>
                <label className="block text-xs font-medium text-zinc-600 dark:text-zinc-400 mb-1">
                  After-Fix Photo Proof *
                </label>
                <input
                  type="file"
                  accept="image/*"
                  onChange={(e) => handleFileUpload(e, 'after')}
                  className="text-xs file:mr-2 file:py-1 file:px-2.5 file:rounded-md file:border-0 file:text-xs file:bg-zinc-200 dark:file:bg-white/10 dark:file:text-zinc-200 text-zinc-700 dark:text-zinc-300"
                />
                {uploadingAfter && <span className="text-[11px] text-zinc-500 block mt-0.5">Uploading...</span>}
                {afterImageKey && <span className="text-[11px] text-emerald-600 dark:text-emerald-400 block mt-0.5">After photo attached</span>}
              </div>
            </div>
          )}

          <div className="flex items-center justify-end gap-2 pt-3 border-t border-zinc-100 dark:border-white/[0.06]">
            <button
              type="button"
              onClick={() => onClose && onClose()}
              disabled={submitting}
              className="px-3 py-1.5 text-xs font-medium text-zinc-600 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-100 cursor-pointer disabled:opacity-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={submitting || uploadingBefore || uploadingAfter}
              className="px-4 py-1.5 rounded-lg bg-zinc-900 hover:bg-zinc-800 dark:bg-zinc-100 dark:hover:bg-white text-white dark:text-zinc-950 text-xs font-medium transition-colors disabled:opacity-50 cursor-pointer"
            >
              {submitting ? 'Updating...' : uploadingBefore || uploadingAfter ? 'Uploading proof...' : 'Save Changes'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};

export default StaffStatusModal;

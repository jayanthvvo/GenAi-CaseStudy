import React from 'react';
import { AlertTriangle, ThumbsUp, ArrowRight, X } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { socialApi } from '../api/socialApi';
import { StatusBadge } from './StatusBadge';

export const DuplicateModal = ({ isOpen, onClose, duplicates = [], onProceedAnyway }) => {
  const navigate = useNavigate();

  if (!isOpen || duplicates.length === 0) return null;

  const handleUpvoteAndNavigate = async (issueId) => {
    try {
      await socialApi.toggleUpvote(issueId);
      navigate(`/issues/${issueId}`);
    } catch (err) {
      navigate(`/issues/${issueId}`);
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-sm flex items-center justify-center p-4">
      <div className="bg-white dark:bg-slate-900 rounded-2xl max-w-lg w-full p-6 shadow-2xl border border-slate-200 dark:border-slate-800 animate-in fade-in zoom-in-95 duration-150">
        <div className="flex items-start justify-between mb-4">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-xl bg-amber-100 dark:bg-amber-950/60 text-amber-700 dark:text-amber-400 flex items-center justify-center shrink-0">
              <AlertTriangle className="w-5 h-5" />
            </div>
            <div>
              <h3 className="text-base font-bold text-slate-900 dark:text-slate-100">
                Similar Issue Detected Nearby!
              </h3>
              <p className="text-xs text-slate-500 dark:text-slate-400">
                We found {duplicates.length} active issue(s) reported within 100 meters.
              </p>
            </div>
          </div>
          <button
            onClick={onClose}
            className="p-1.5 text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 rounded-lg hover:bg-slate-100 dark:hover:bg-slate-800 transition"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <p className="text-xs text-slate-600 dark:text-slate-300 mb-4 bg-amber-50 dark:bg-amber-950/40 border border-amber-200/80 dark:border-amber-800/80 rounded-xl p-3 leading-relaxed">
          To prevent duplicate dispatch by municipal teams, please consider <strong className="text-slate-900 dark:text-slate-100">upvoting the existing issue</strong> instead of logging a new one. Upvoting increases its priority for city crews!
        </p>

        {/* Duplicates List */}
        <div className="max-h-60 overflow-y-auto space-y-2.5 mb-6 pr-1">
          {duplicates.map((item) => (
            <div
              key={item.id}
              className="p-3 rounded-xl border border-slate-200 dark:border-slate-700 bg-slate-50/50 dark:bg-slate-800/60 hover:bg-slate-100/70 dark:hover:bg-slate-800 transition flex items-center justify-between gap-3"
            >
              <div className="flex-1 min-w-0">
                <div className="flex items-center gap-2 mb-1">
                  <span className="text-[10px] font-mono font-semibold text-slate-500 dark:text-slate-400">
                    {item.trackingNumber}
                  </span>
                  <StatusBadge status={item.status} />
                  <span className="text-[10px] text-amber-700 dark:text-amber-300 font-semibold bg-amber-100/80 dark:bg-amber-950/70 px-1.5 py-0.5 rounded">
                    {item.distanceMeters}m away
                  </span>
                </div>
                <h4 className="text-xs font-bold text-slate-900 dark:text-slate-100 truncate">
                  {item.title}
                </h4>
                <p className="text-[11px] text-slate-500 dark:text-slate-400 truncate">
                  {item.addressText}
                </p>
              </div>

              <button
                onClick={() => handleUpvoteAndNavigate(item.id)}
                className="shrink-0 flex items-center gap-1.5 bg-sky-600 hover:bg-sky-700 text-white text-xs font-semibold py-1.5 px-3 rounded-lg shadow-sm transition"
              >
                <ThumbsUp className="w-3.5 h-3.5" />
                Upvote ({item.upvoteCount})
              </button>
            </div>
          ))}
        </div>

        {/* Action Buttons */}
        <div className="flex items-center justify-end gap-3 pt-3 border-t border-slate-100 dark:border-slate-800">
          <button
            onClick={onClose}
            className="px-4 py-2 text-xs font-medium text-slate-600 dark:text-slate-400 hover:text-slate-800 dark:hover:text-slate-200 transition"
          >
            Cancel
          </button>
          <button
            onClick={onProceedAnyway}
            className="flex items-center gap-1.5 px-4 py-2 text-xs font-bold text-slate-700 dark:text-slate-200 bg-slate-100 dark:bg-slate-800 hover:bg-slate-200 dark:hover:bg-slate-700 rounded-lg transition"
          >
            Submit Anyway as New Issue
            <ArrowRight className="w-3.5 h-3.5" />
          </button>
        </div>
      </div>
    </div>
  );
};

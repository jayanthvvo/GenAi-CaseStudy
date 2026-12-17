import React from 'react';
import { Link, useNavigate, useLocation } from 'react-router-dom';
import { StatusBadge } from './StatusBadge';
import { PriorityBadge } from './PriorityBadge';
import { SlaTimerBadge } from './SlaTimerBadge';
import { ProtectedImage } from './ProtectedImage';
import { MapPin, ThumbsUp } from 'lucide-react';

export const IssueCard = ({ issue }) => {
  const navigate = useNavigate();
  const location = useLocation();
  const returnTo = `${location.pathname}${location.search}`;

  return (
    <Link
      to={`/issues/${issue.id}`}
      state={{ from: returnTo }}
      className="group flex flex-col justify-between rounded-xl bg-white dark:bg-[#111215] border border-zinc-200/80 dark:border-white/[0.08] hover:border-zinc-300 dark:hover:border-white/[0.18] transition-colors overflow-hidden"
    >
      {/* Optional Clean Evidence Thumbnail (rendered only when a photo exists) */}
      {issue.thumbnailUrl && (
        <div className="h-36 bg-zinc-100 dark:bg-[#16181d] overflow-hidden border-b border-zinc-100 dark:border-white/[0.06]">
          <ProtectedImage
            src={issue.thumbnailUrl}
            alt={issue.title}
            className="w-full h-full object-cover group-hover:scale-[1.02] transition-transform duration-300"
          />
        </div>
      )}

      {/* Card Body */}
      <div className="p-4 flex-1 flex flex-col justify-between gap-3">
        <div className="space-y-2.5">
          {/* Top Row: Status + Tracking ID */}
          <div className="flex items-center justify-between gap-2">
            <StatusBadge status={issue.status} size="sm" />
            <span className="text-[11px] font-mono text-zinc-400 dark:text-zinc-500 truncate">
              {issue.trackingNumber}
            </span>
          </div>

          {/* Issue Title */}
          <h3 className="text-[14px] font-semibold text-zinc-900 dark:text-zinc-100 group-hover:text-zinc-600 dark:group-hover:text-zinc-300 transition-colors line-clamp-2 leading-snug">
            {issue.title}
          </h3>

          {/* Quiet summary if no thumbnail so text-only cards read naturally */}
          {!issue.thumbnailUrl && issue.description && (
            <p className="text-xs text-zinc-500 dark:text-zinc-400 line-clamp-2 leading-relaxed">
              {issue.description}
            </p>
          )}

          {/* Location & Department */}
          <div className="flex items-center justify-between gap-2 text-xs text-zinc-500 dark:text-zinc-400">
            {issue.addressText ? (
              <div className="flex items-center gap-1.5 min-w-0">
                <MapPin className="w-3 h-3 shrink-0 text-zinc-400 dark:text-zinc-500" />
                <span className="truncate">{issue.addressText}</span>
              </div>
            ) : (
              <span className="truncate">{issue.categoryName}</span>
            )}
            {(issue.departmentName || issue.categoryName) && issue.addressText && (
              <span className="text-[11px] text-zinc-400 dark:text-zinc-500 truncate shrink-0 max-w-[120px]">
                {issue.departmentName || issue.categoryName}
              </span>
            )}
          </div>
        </div>

        {/* Minimal Footer */}
        <div className="pt-3 border-t border-zinc-100 dark:border-white/[0.06] flex items-center justify-between gap-2">
          <div className="flex items-center gap-3 min-w-0">
            <PriorityBadge priority={issue.priority} />
            <SlaTimerBadge
              isOverdue={issue.isOverdue}
              slaDeadline={issue.slaDeadline}
              status={issue.status}
            />
          </div>

          <div className="flex items-center gap-2.5 shrink-0">
            {issue.latitude != null &&
              issue.longitude != null &&
              Number.isFinite(Number(issue.latitude)) &&
              Number.isFinite(Number(issue.longitude)) && (
                <button
                  type="button"
                  onClick={(e) => {
                    e.preventDefault();
                    e.stopPropagation();
                    navigate(`/?view=map&lat=${issue.latitude}&lng=${issue.longitude}`);
                  }}
                  title="View on map"
                  className="inline-flex items-center gap-1 text-[11px] font-medium text-zinc-500 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-100 transition-colors cursor-pointer"
                >
                  <MapPin className="w-3 h-3" />
                  <span>Map</span>
                </button>
              )}

            <span className="inline-flex items-center gap-1 text-[11px] font-medium text-zinc-500 dark:text-zinc-400 tabular-nums">
              <ThumbsUp className="w-3 h-3" />
              <span>{issue.upvoteCount || 0}</span>
            </span>
          </div>
        </div>
      </div>
    </Link>
  );
};

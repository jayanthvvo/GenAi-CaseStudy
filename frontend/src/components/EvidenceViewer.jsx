import React, { useState } from 'react';
import { Eye, CheckCircle2, Image as ImageIcon } from 'lucide-react';
import { ProtectedImage } from './ProtectedImage';

export const EvidenceViewer = ({ initialEvidence = [], reopenEvidence = [], beforeImage, afterImage, resolutionNotes }) => {
  const [selectedImage, setSelectedImage] = useState(null);

  const resolveUrl = (img) => {
    if (!img) return null;
    if (typeof img === 'string') {
      return img.startsWith('/api') || img.startsWith('http') ? img : `/api/v1/media/download/${img}`;
    }
    if (img.fileUrl) return img.fileUrl;
    if (img.fileKey) return `/api/v1/media/download/${img.fileKey}`;
    return null;
  };

  const beforeUrl = resolveUrl(beforeImage);
  const afterUrl = resolveUrl(afterImage);

  return (
    <div className="bg-white dark:bg-[#111215] rounded-2xl border border-zinc-200/80 dark:border-white/[0.08] p-6 shadow-sm">
      <h3 className="text-base font-bold text-zinc-950 dark:text-zinc-50 mb-4 flex items-center gap-2">
        <Eye className="w-5 h-5 text-indigo-600 dark:text-indigo-400" />
        <span>Visual Evidence & Resolution Proof</span>
      </h3>

      {/* Resolution Proof Before & After Comparison */}
      {(beforeImage || afterImage) && (
        <div className="mb-6 bg-zinc-50/60 dark:bg-[#14161b] border border-zinc-200/80 dark:border-white/[0.06] rounded-xl p-4">
          <div className="flex items-center gap-2 mb-3">
            <CheckCircle2 className="w-4 h-4 text-emerald-500" />
            <h4 className="text-xs font-mono font-bold uppercase tracking-wider text-zinc-700 dark:text-zinc-300">
              Staff Resolution Proof (Before & After)
            </h4>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {/* Before Photo Uploaded by Staff */}
            <div>
              <span className="text-[11px] font-semibold text-zinc-600 dark:text-zinc-400 block mb-1.5 flex items-center gap-1.5">
                <span className="w-2 h-2 rounded-full bg-amber-500"></span>
                <span>Before Work Commenced</span>
              </span>
              {beforeUrl ? (
                <div
                  onClick={() => setSelectedImage(beforeUrl)}
                  className="group relative h-52 rounded-xl overflow-hidden border border-zinc-200/80 dark:border-white/[0.08] cursor-pointer bg-zinc-100 dark:bg-black/30 shadow-xs"
                >
                  <ProtectedImage
                    src={beforeUrl}
                    alt="Staff Before Work Proof"
                    className="w-full h-full object-cover group-hover:scale-105 transition duration-300"
                  />
                  <div className="absolute inset-0 bg-black/30 opacity-0 group-hover:opacity-100 transition flex items-center justify-center text-white text-xs font-medium">
                    Click to Enlarge
                  </div>
                </div>
              ) : (
                <div className="h-52 rounded-xl border border-dashed border-zinc-300 dark:border-white/10 flex flex-col items-center justify-center text-xs text-zinc-400 gap-1.5">
                  <ImageIcon className="w-6 h-6 opacity-40" />
                  <span>No before photo uploaded</span>
                </div>
              )}
            </div>

            {/* After Photo Uploaded by Staff */}
            <div>
              <span className="text-[11px] font-semibold text-zinc-600 dark:text-zinc-400 block mb-1.5 flex items-center gap-1.5">
                <span className="w-2 h-2 rounded-full bg-emerald-500"></span>
                <span>After Work Completed</span>
              </span>
              {afterUrl ? (
                <div
                  onClick={() => setSelectedImage(afterUrl)}
                  className="group relative h-52 rounded-xl overflow-hidden border border-zinc-200/80 dark:border-white/[0.08] cursor-pointer bg-zinc-100 dark:bg-black/30 shadow-xs"
                >
                  <ProtectedImage
                    src={afterUrl}
                    alt="Staff After Work Proof"
                    className="w-full h-full object-cover group-hover:scale-105 transition duration-300"
                  />
                  <div className="absolute inset-0 bg-black/30 opacity-0 group-hover:opacity-100 transition flex items-center justify-center text-white text-xs font-medium">
                    Click to Enlarge
                  </div>
                </div>
              ) : (
                <div className="h-52 rounded-xl border border-dashed border-zinc-300 dark:border-white/10 flex flex-col items-center justify-center text-xs text-zinc-400 gap-1.5">
                  <ImageIcon className="w-6 h-6 opacity-40" />
                  <span>No after photo uploaded</span>
                </div>
              )}
            </div>
          </div>

          {resolutionNotes && (
            <div className="mt-4 pt-3 border-t border-zinc-200/80 dark:border-white/[0.06]">
              <span className="text-xs font-mono font-bold text-zinc-700 dark:text-zinc-300 block mb-1">
                Staff Resolution Notes:
              </span>
              <p className="text-xs text-zinc-600 dark:text-zinc-300 bg-white dark:bg-[#16181d] p-3 rounded-xl border border-zinc-200/80 dark:border-white/[0.06] leading-relaxed">
                {resolutionNotes}
              </p>
            </div>
          )}
        </div>
      )}

      {/* Initial Citizen Complaint Photos */}
      <div>
        <h4 className="text-xs font-mono font-bold uppercase tracking-wider text-zinc-500 dark:text-zinc-400 mb-3">
          Citizen Submitted Photos ({initialEvidence.length})
        </h4>

        {initialEvidence.length === 0 ? (
          <p className="text-xs text-zinc-400 italic">No initial photos attached</p>
        ) : (
          <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 gap-3">
            {initialEvidence.map((att) => {
              const url = resolveUrl(att);
              return (
                <div
                  key={att.id || Math.random()}
                  onClick={() => url && setSelectedImage(url)}
                  className="group relative h-28 rounded-xl overflow-hidden border border-zinc-200/80 dark:border-white/[0.08] cursor-pointer bg-zinc-100 dark:bg-black/30 shadow-xs"
                >
                  <ProtectedImage
                    src={url}
                    alt="Citizen Complaint Photo"
                    className="w-full h-full object-cover group-hover:scale-105 transition duration-300"
                  />
                </div>
              );
            })}
          </div>
        )}
      </div>

      {/* Citizen Reopen / Dispute Photos */}
      {reopenEvidence.length > 0 && (
        <div className="mt-6 pt-5 border-t border-zinc-200/80 dark:border-white/[0.06]">
          <h4 className="text-xs font-mono font-bold uppercase tracking-wider text-rose-600 dark:text-rose-400 mb-3">
            Reopen / Dispute Photos ({reopenEvidence.length})
          </h4>
          <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 gap-3">
            {reopenEvidence.map((att, idx) => {
              const url = resolveUrl(att);
              return (
                <div
                  key={att.id || `reopen-${idx}`}
                  onClick={() => url && setSelectedImage(url)}
                  className="group relative h-28 rounded-xl overflow-hidden border border-rose-200/80 dark:border-rose-500/20 cursor-pointer bg-zinc-100 dark:bg-black/30 shadow-xs"
                >
                  <ProtectedImage
                    src={url}
                    alt="Reopen Dispute Photo"
                    className="w-full h-full object-cover group-hover:scale-105 transition duration-300"
                  />
                </div>
              );
            })}
          </div>
        </div>
      )}

      {/* Lightbox Modal */}
      {selectedImage && (
        <div
          onClick={() => setSelectedImage(null)}
          className="fixed inset-0 bg-black/80 z-50 flex items-center justify-center p-4 backdrop-blur-md cursor-zoom-out"
        >
          <ProtectedImage
            src={selectedImage}
            alt="Expanded View"
            className="max-h-[90vh] max-w-[90vw] object-contain rounded-2xl shadow-2xl border border-white/10"
          />
        </div>
      )}
    </div>
  );
};

export default EvidenceViewer;

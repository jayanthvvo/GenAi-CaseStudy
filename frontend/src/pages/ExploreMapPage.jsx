import React from 'react';
import { Link } from 'react-router-dom';
import { IssueMap, BENGALURU_CENTER } from '../components/IssueMap';
import { MapPin, PlusCircle, ArrowLeft, Layers, Compass } from 'lucide-react';
import { useAuth } from '../context/AuthContext';

export const ExploreMapPage = () => {
  const { isAuthenticated, isResident } = useAuth();

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-5 space-y-4">
      {/* Header Bar */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 p-4 sm:p-5 bg-white/80 dark:bg-[#111215]/80 rounded-2xl border border-zinc-200/80 dark:border-white/[0.08] backdrop-blur-md shadow-xs">
        <div>
          <div className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[11px] font-mono font-semibold bg-indigo-500/10 text-indigo-600 dark:text-indigo-400 border border-indigo-500/20 mb-1">
            <Compass className="w-3.5 h-3.5" />
            <span>Bengaluru City Exploration Map</span>
          </div>
          <h1 className="text-xl sm:text-2xl font-extrabold text-zinc-950 dark:text-zinc-50 tracking-tight">
            City Boundary & Location Explorer
          </h1>
          <p className="text-xs text-zinc-600 dark:text-zinc-400 mt-0.5">
            Pristine city map of Bengaluru (~709 km² BBMP limits). Click anywhere to inspect and copy GPS coordinates.
          </p>
        </div>

        <div className="flex items-center gap-2 self-start sm:self-auto shrink-0">
          <Link
            to="/"
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border border-zinc-200/80 dark:border-white/[0.08] bg-zinc-50 dark:bg-white/[0.04] hover:bg-zinc-100 dark:hover:bg-white/[0.08] text-zinc-700 dark:text-zinc-300 text-xs font-semibold transition cursor-pointer"
          >
            <ArrowLeft className="w-3.5 h-3.5" />
            <span>Grievance Feed</span>
          </Link>

          {(!isAuthenticated || isResident) && (
            <Link
              to={isAuthenticated ? '/report-issue' : '/login'}
              className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-xl bg-zinc-950 hover:bg-zinc-800 dark:bg-white dark:hover:bg-zinc-100 text-white dark:text-zinc-950 text-xs font-bold transition shadow-xs cursor-pointer"
            >
              <PlusCircle className="w-3.5 h-3.5" />
              <span>Report Issue</span>
            </Link>
          )}
        </div>
      </div>

      {/* Pure Exploration Map with Zero Issue Pins */}
      <IssueMap
        issues={[]}
        height="calc(100vh - 195px)"
        center={BENGALURU_CENTER}
        zoom={13}
        defaultShowBoundary={true}
        defaultShowWaterBodies={true}
      />
    </div>
  );
};

export default ExploreMapPage;

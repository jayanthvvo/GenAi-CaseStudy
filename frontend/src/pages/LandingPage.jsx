import React from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, CheckCircle2, MapPin, MessageSquare } from 'lucide-react';

export const LandingPage = () => {
  return (
    <div className="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 py-16 sm:py-24 space-y-16">
      {/* Hero */}
      <section className="space-y-6 max-w-2xl">
        <div className="inline-flex items-center gap-2 px-2.5 py-1 rounded-full border border-zinc-200/80 dark:border-white/[0.08] bg-white dark:bg-[#111215] text-[11px] font-medium text-zinc-600 dark:text-zinc-400">
          <span className="w-1.5 h-1.5 rounded-full bg-emerald-500" />
          <span>Bengaluru Civic Resolution Platform</span>
        </div>

        <h1 className="text-3xl sm:text-5xl font-semibold tracking-tight text-zinc-950 dark:text-zinc-50 leading-[1.12]">
          Report civic issues. Track real resolution.
        </h1>

        <p className="text-sm sm:text-base text-zinc-500 dark:text-zinc-400 leading-relaxed">
          Log municipal infrastructure grievances with location and photographic evidence, monitor SLA timelines, and coordinate directly with city field teams.
        </p>

        <div className="flex flex-wrap items-center gap-3 pt-2">
          <Link
            to="/login"
            className="inline-flex items-center gap-2 px-5 py-2.5 rounded-lg bg-zinc-900 hover:bg-zinc-800 dark:bg-zinc-100 dark:hover:bg-white text-white dark:text-zinc-950 text-xs sm:text-sm font-medium transition-colors"
          >
            <span>Login</span>
            <ArrowRight className="w-4 h-4" />
          </Link>

          <Link
            to="/register"
            className="inline-flex items-center gap-2 px-5 py-2.5 rounded-lg bg-white dark:bg-[#111215] hover:bg-zinc-50 dark:hover:bg-white/[0.05] text-zinc-900 dark:text-zinc-100 border border-zinc-200/80 dark:border-white/[0.1] text-xs sm:text-sm font-medium transition-colors"
          >
            <span>Register</span>
          </Link>
        </div>
      </section>

      {/* Minimal Feature Cards */}
      <section className="grid grid-cols-1 md:grid-cols-3 gap-4 pt-4 border-t border-zinc-200/70 dark:border-white/[0.06]">
        <div className="bg-white dark:bg-[#111215] rounded-xl border border-zinc-200/80 dark:border-white/[0.08] p-5 space-y-2.5">
          <MapPin className="w-4 h-4 text-zinc-500 dark:text-zinc-400" />
          <h2 className="text-sm font-semibold text-zinc-900 dark:text-zinc-100">
            Geotagged Reporting
          </h2>
          <p className="text-xs text-zinc-500 dark:text-zinc-400 leading-relaxed">
            Pinpoint potholes, streetlight outages, sanitation dumps, and water leaks within city boundaries with photo proof.
          </p>
        </div>

        <div className="bg-white dark:bg-[#111215] rounded-xl border border-zinc-200/80 dark:border-white/[0.08] p-5 space-y-2.5">
          <CheckCircle2 className="w-4 h-4 text-zinc-500 dark:text-zinc-400" />
          <h2 className="text-sm font-semibold text-zinc-900 dark:text-zinc-100">
            SLA &amp; Live Tracking
          </h2>
          <p className="text-xs text-zinc-500 dark:text-zinc-400 leading-relaxed">
            Follow every grievance from initial triage through crew dispatch and verified before-and-after completion.
          </p>
        </div>

        <div className="bg-white dark:bg-[#111215] rounded-xl border border-zinc-200/80 dark:border-white/[0.08] p-5 space-y-2.5">
          <MessageSquare className="w-4 h-4 text-zinc-500 dark:text-zinc-400" />
          <h2 className="text-sm font-semibold text-zinc-900 dark:text-zinc-100">
            AI Civic Assistants
          </h2>
          <p className="text-xs text-zinc-500 dark:text-zinc-400 leading-relaxed">
            Dedicated copilots for citizens, field technicians, and administrators once signed in to the dashboard.
          </p>
        </div>
      </section>
    </div>
  );
};

export default LandingPage;

import React, { useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { NotificationDropdown } from './NotificationDropdown';
import { SettingsModal } from './SettingsModal';
import {
  MapPin,
  PlusCircle,
  ClipboardList,
  Settings,
} from 'lucide-react';

export const Navbar = () => {
  const { isAuthenticated, loading: authLoading, isResident, isStaff, isAdmin } = useAuth();
  const [isSettingsOpen, setIsSettingsOpen] = useState(false);
  const location = useLocation();

  const isActive = (path) => location.pathname === path;

  const navLinkClass = (active) =>
    `inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium whitespace-nowrap transition-colors ${
      active
        ? 'bg-white dark:bg-white/[0.12] text-zinc-950 dark:text-white shadow-2xs font-semibold'
        : 'text-zinc-600 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-white hover:bg-white/50 dark:hover:bg-white/[0.06]'
    }`;

  return (
    <>
      <nav className="glass-panel sticky top-0 z-40 shrink-0 border-b border-zinc-200/80 dark:border-white/[0.08] transition-colors duration-200">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
          <div className="flex items-center justify-between gap-3 h-16">
            {/* Logo & Brand */}
            <div className="flex items-center gap-6 min-w-0">
              <Link to="/" className="group flex items-center gap-2.5 select-none shrink-0">
                <div className="relative w-8 h-8 rounded-xl bg-zinc-900 dark:bg-zinc-100 flex items-center justify-center text-white dark:text-zinc-950 transition-transform duration-200 group-hover:scale-105">
                  <MapPin className="w-4 h-4" />
                </div>
                <span className="font-semibold text-sm tracking-tight text-zinc-900 dark:text-zinc-100 leading-tight">
                  CityReporter
                </span>
              </Link>

              {/* Navigation Links (only visible after login) */}
              {isAuthenticated && (
                <div className="hidden md:flex items-center gap-1 bg-zinc-100/70 dark:bg-white/[0.04] p-1 rounded-xl border border-zinc-200/50 dark:border-white/[0.04]">
                  <Link to="/" className={navLinkClass(location.pathname === '/' || location.pathname === '/dashboard')}>
                    All Issues
                  </Link>

                  <Link to="/map" className={navLinkClass(location.pathname === '/map')}>
                    Map
                  </Link>

                  {isResident && (
                    <Link
                      to="/report-issue"
                      className={navLinkClass(isActive('/report-issue'))}
                    >
                      <PlusCircle className="w-3.5 h-3.5 text-zinc-500 dark:text-zinc-400" />
                      <span>Report Issue</span>
                    </Link>
                  )}

                  {isResident && (
                    <Link
                      to="/my-reports"
                      className={navLinkClass(isActive('/my-reports'))}
                    >
                      <ClipboardList className="w-3.5 h-3.5 text-zinc-500 dark:text-zinc-400" />
                      <span>My Reports</span>
                    </Link>
                  )}

                  {isStaff && (
                    <Link to="/staff" className={navLinkClass(isActive('/staff'))}>
                      Staff Queue
                    </Link>
                  )}

                  {isAdmin && (
                    <Link to="/admin" className={navLinkClass(isActive('/admin'))}>
                      Admin
                    </Link>
                  )}
                </div>
              )}
            </div>

            {/* Right side: Notifications & Settings Modal */}
            <div className="flex items-center gap-2 shrink-0">
              {isAuthenticated && !authLoading ? (
                <>
                  <NotificationDropdown />

                  <button
                    type="button"
                    onClick={() => setIsSettingsOpen(true)}
                    title="Account Settings & Profile"
                    className="flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg border border-zinc-200/80 dark:border-white/[0.08] bg-white dark:bg-white/[0.04] text-zinc-700 dark:text-zinc-200 hover:bg-zinc-50 dark:hover:bg-white/[0.08] transition text-xs font-medium cursor-pointer"
                    aria-label="Settings"
                  >
                    <Settings className="w-3.5 h-3.5 text-zinc-500 dark:text-zinc-400" />
                    <span className="hidden sm:inline">Settings</span>
                  </button>
                </>
              ) : (
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => setIsSettingsOpen(true)}
                    title="Appearance & Theme"
                    className="p-2 text-zinc-500 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-white hover:bg-zinc-100 dark:hover:bg-white/[0.06] rounded-lg transition cursor-pointer"
                    aria-label="Settings"
                  >
                    <Settings className="w-4 h-4" />
                  </button>

                  <Link
                    to="/login"
                    className="px-3 py-1.5 text-xs font-medium text-zinc-700 dark:text-zinc-200 hover:text-zinc-950 dark:hover:text-white transition"
                  >
                    Sign In
                  </Link>
                  <Link
                    to="/register"
                    className="px-3 py-1.5 text-xs font-medium text-white bg-zinc-900 hover:bg-zinc-800 dark:bg-zinc-100 dark:hover:bg-white dark:text-zinc-950 rounded-lg transition"
                  >
                    Register
                  </Link>
                </div>
              )}
            </div>
          </div>
        </div>
      </nav>

      {/* Settings Modal (Theme Dark/Light Mode + Preferences) */}
      <SettingsModal
        isOpen={isSettingsOpen}
        onClose={() => setIsSettingsOpen(false)}
      />
    </>
  );
};

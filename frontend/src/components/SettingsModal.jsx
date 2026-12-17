import React, { useState, useEffect } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { useTheme } from '../context/ThemeContext';
import { useAuth } from '../context/AuthContext';
import {
  X,
  Sun,
  Moon,
  User,
  Mail,
  Phone,
  Lock,
  KeyRound,
  AlertCircle,
  CheckCircle2,
  Loader2,
  LogIn,
  LogOut,
  Palette,
  Eye,
  EyeOff,
  Building2,
  Shield,
  Settings2,
  Check,
} from 'lucide-react';

export const SettingsModal = ({ isOpen, onClose }) => {
  const { theme, setTheme } = useTheme();
  const { user, updateUserProfile, logout } = useAuth();
  const navigate = useNavigate();

  const [activeTab, setActiveTab] = useState('profile');

  // Profile form state
  const [fullName, setFullName] = useState('');
  const [phoneNumber, setPhoneNumber] = useState('');
  const [showPasswordSection, setShowPasswordSection] = useState(false);
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');

  // Password visibility toggles
  const [showCurrentPass, setShowCurrentPass] = useState(false);
  const [showNewPass, setShowNewPass] = useState(false);
  const [showConfirmPass, setShowConfirmPass] = useState(false);

  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  // Sync state whenever modal opens or user changes
  useEffect(() => {
    if (user) {
      setFullName(user.fullName || '');
      setPhoneNumber(user.phoneNumber || '');
      setShowPasswordSection(false);
      setCurrentPassword('');
      setNewPassword('');
      setConfirmPassword('');
      setShowCurrentPass(false);
      setShowNewPass(false);
      setShowConfirmPass(false);
      setError('');
      setSuccess('');
    } else {
      setActiveTab('appearance');
    }
  }, [user, isOpen]);

  // Close on Escape key
  useEffect(() => {
    const handleKeyDown = (e) => {
      if (e.key === 'Escape' && isOpen) {
        onClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, onClose]);

  if (!isOpen) return null;

  const handleProfileSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');

    if (!fullName.trim()) {
      setError('Full name cannot be empty.');
      return;
    }

    if (showPasswordSection) {
      if (!currentPassword) {
        setError('Current password is required to update your password.');
        return;
      }
      if (newPassword.length < 6) {
        setError('New password must be at least 6 characters long.');
        return;
      }
      if (newPassword !== confirmPassword) {
        setError('New password and confirmation password do not match.');
        return;
      }
    }

    setSaving(true);
    try {
      const payload = {
        fullName: fullName.trim(),
        phoneNumber: phoneNumber.trim() || null,
      };

      if (showPasswordSection) {
        payload.currentPassword = currentPassword;
        payload.newPassword = newPassword;
      }

      await updateUserProfile(payload);
      setSuccess('Profile updated successfully!');
      setShowPasswordSection(false);
      setCurrentPassword('');
      setNewPassword('');
      setConfirmPassword('');
    } catch (err) {
      const msg =
        err.response?.data?.message ||
        err.response?.data?.error ||
        err.message ||
        'Failed to update profile. Please try again.';
      setError(msg);
    } finally {
      setSaving(false);
    }
  };

  const getRoleBadge = (role) => {
    switch (role) {
      case 'ROLE_ADMIN':
        return {
          label: 'City Admin Officer',
          icon: Shield,
          color: 'bg-rose-50 text-rose-700 dark:bg-rose-950/40 dark:text-rose-300 border border-rose-200 dark:border-rose-900/60',
        };
      case 'ROLE_STAFF':
        return {
          label: 'Municipal Staff',
          icon: Building2,
          color: 'bg-amber-50 text-amber-700 dark:bg-amber-950/40 dark:text-amber-300 border border-amber-200 dark:border-amber-900/60',
        };
      default:
        return {
          label: 'Resident',
          icon: User,
          color: 'bg-emerald-50 text-emerald-700 dark:bg-emerald-950/40 dark:text-emerald-300 border border-emerald-200 dark:border-emerald-900/60',
        };
    }
  };

  const roleInfo = getRoleBadge(user?.role);
  const RoleIcon = roleInfo.icon;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-5">
      {/* Blurred Backdrop */}
      <div
        className="fixed inset-0 bg-zinc-950/50 dark:bg-black/70 backdrop-blur-md transition-opacity animate-in fade-in duration-200"
        onClick={onClose}
      />

      {/* Modal Dialog */}
      <div className="relative w-full max-w-lg bg-white dark:bg-[#111215] rounded-3xl shadow-2xl border border-zinc-200/90 dark:border-white/[0.08] z-10 overflow-hidden transition-all transform animate-in fade-in zoom-in-95 duration-150 flex flex-col max-h-[88vh]">
        {/* Header */}
        <div className="px-6 pt-6 pb-4 border-b border-zinc-100 dark:border-white/[0.06] shrink-0">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 rounded-2xl bg-zinc-100 dark:bg-white/[0.06] border border-zinc-200/80 dark:border-white/[0.08] flex items-center justify-center text-zinc-900 dark:text-zinc-100 shadow-2xs">
                <Settings2 className="w-5 h-5 text-zinc-700 dark:text-zinc-300" />
              </div>
              <div>
                <h2 className="text-base font-bold text-zinc-900 dark:text-zinc-100 tracking-tight">
                  Settings & Preferences
                </h2>
                <p className="text-xs text-zinc-500 dark:text-zinc-400">
                  {user ? 'Manage your account profile and display theme' : 'Configure interface theme and preferences'}
                </p>
              </div>
            </div>
            <button
              onClick={onClose}
              className="w-8 h-8 rounded-full bg-zinc-100/80 dark:bg-white/[0.06] hover:bg-zinc-200 dark:hover:bg-white/[0.12] text-zinc-500 hover:text-zinc-900 dark:hover:text-white transition flex items-center justify-center cursor-pointer"
              title="Close"
              aria-label="Close"
            >
              <X className="w-4 h-4" />
            </button>
          </div>

          {/* Segmented Pill Tabs */}
          <div className="mt-5 p-1 bg-zinc-100/80 dark:bg-white/[0.04] rounded-2xl flex gap-1 border border-zinc-200/60 dark:border-white/[0.04]">
            <button
              type="button"
              onClick={() => setActiveTab('profile')}
              className={`flex-1 flex items-center justify-center gap-2 py-2 px-3 text-xs font-semibold rounded-xl transition-all cursor-pointer ${
                activeTab === 'profile'
                  ? 'bg-white dark:bg-[#1c1e24] text-zinc-900 dark:text-white shadow-2xs'
                  : 'text-zinc-600 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-white'
              }`}
            >
              <User className="w-3.5 h-3.5" />
              <span>Profile</span>
            </button>

            <button
              type="button"
              onClick={() => setActiveTab('appearance')}
              className={`flex-1 flex items-center justify-center gap-2 py-2 px-3 text-xs font-semibold rounded-xl transition-all cursor-pointer ${
                activeTab === 'appearance'
                  ? 'bg-white dark:bg-[#1c1e24] text-zinc-900 dark:text-white shadow-2xs'
                  : 'text-zinc-600 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-white'
              }`}
            >
              <Palette className="w-3.5 h-3.5" />
              <span>Appearance</span>
            </button>
          </div>
        </div>

        {/* Modal Scrollable Body */}
        <div className="p-6 overflow-y-auto space-y-5 flex-1">
          {/* TAB 1: USER PROFILE */}
          {activeTab === 'profile' && (
            <div>
              {user ? (
                <form onSubmit={handleProfileSubmit} className="space-y-4">
                  {/* Hero Profile Identity Card */}
                  <div className="relative overflow-hidden p-4 rounded-2xl bg-gradient-to-br from-zinc-50 via-zinc-50 to-zinc-100/80 dark:from-[#16171b] dark:via-[#16171b] dark:to-[#1a1c22] border border-zinc-200/80 dark:border-white/[0.08] shadow-2xs">
                    <div className="flex items-center gap-3.5">
                      <div className="w-13 h-13 rounded-2xl bg-gradient-to-tr from-sky-500 via-indigo-500 to-violet-600 text-white font-bold text-xl flex items-center justify-center shadow-sm ring-4 ring-sky-500/10 dark:ring-indigo-500/20 shrink-0">
                        {user.fullName ? user.fullName.charAt(0).toUpperCase() : 'U'}
                      </div>
                      <div className="min-w-0 flex-1">
                        <div className="flex items-center gap-2 flex-wrap">
                          <h3 className="font-bold text-sm text-zinc-900 dark:text-zinc-100 truncate">
                            {user.fullName || 'Citizen User'}
                          </h3>
                          <span
                            className={`inline-flex items-center gap-1 text-[10px] font-bold px-2 py-0.5 rounded-full uppercase tracking-wider ${roleInfo.color}`}
                          >
                            <RoleIcon className="w-3 h-3" />
                            {roleInfo.label}
                          </span>
                        </div>
                        <div className="text-xs text-zinc-500 dark:text-zinc-400 font-mono truncate mt-0.5">
                          {user.email}
                        </div>
                        {user.departmentName && (
                          <div className="inline-flex items-center gap-1 text-[11px] font-medium text-indigo-600 dark:text-indigo-400 mt-1">
                            <Building2 className="w-3 h-3" />
                            <span>{user.departmentName}</span>
                          </div>
                        )}
                      </div>
                    </div>
                  </div>

                  {/* Feedback Alerts */}
                  {success && (
                    <div className="flex items-center gap-2.5 p-3 text-xs text-emerald-800 dark:text-emerald-200 bg-emerald-50 dark:bg-emerald-950/40 border border-emerald-200 dark:border-emerald-800/60 rounded-xl animate-in fade-in duration-200">
                      <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
                      <span className="font-medium">{success}</span>
                    </div>
                  )}

                  {error && (
                    <div className="flex items-center gap-2.5 p-3 text-xs text-rose-800 dark:text-rose-200 bg-rose-50 dark:bg-rose-950/40 border border-rose-200 dark:border-rose-800/60 rounded-xl animate-in fade-in duration-200">
                      <AlertCircle className="w-4 h-4 text-rose-600 shrink-0" />
                      <span className="font-medium">{error}</span>
                    </div>
                  )}

                  {/* Form Input: Full Name */}
                  <div>
                    <label className="block text-xs font-semibold text-zinc-700 dark:text-zinc-300 mb-1.5">
                      Full Name <span className="text-rose-500">*</span>
                    </label>
                    <div className="relative">
                      <div className="absolute inset-y-0 left-0 pl-3.5 flex items-center pointer-events-none text-zinc-400 dark:text-zinc-500">
                        <User className="w-4 h-4" />
                      </div>
                      <input
                        type="text"
                        value={fullName}
                        onChange={(e) => setFullName(e.target.value)}
                        placeholder="Your full legal name"
                        required
                        className="w-full pl-10 pr-3.5 py-2.5 text-sm bg-zinc-50/70 dark:bg-[#16181d] text-zinc-900 dark:text-zinc-100 placeholder-zinc-400 dark:placeholder-zinc-500 border border-zinc-200 dark:border-white/[0.08] rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-500/20 focus:border-indigo-500 dark:focus:border-indigo-500 transition"
                      />
                    </div>
                  </div>

                  {/* Form Input: Registered Email (Read-Only) */}
                  <div>
                    <label className="block text-xs font-semibold text-zinc-700 dark:text-zinc-300 mb-1.5">
                      Email Address
                    </label>
                    <div className="relative">
                      <div className="absolute inset-y-0 left-0 pl-3.5 flex items-center pointer-events-none text-zinc-400 dark:text-zinc-500">
                        <Mail className="w-4 h-4" />
                      </div>
                      <input
                        type="email"
                        value={user.email || ''}
                        disabled
                        className="w-full pl-10 pr-9 py-2.5 text-sm bg-zinc-100/70 dark:bg-white/[0.02] text-zinc-500 dark:text-zinc-400 border border-zinc-200/60 dark:border-white/[0.06] rounded-xl cursor-not-allowed font-mono"
                      />
                      <div className="absolute inset-y-0 right-0 pr-3.5 flex items-center pointer-events-none text-zinc-400">
                        <Lock className="w-3.5 h-3.5" />
                      </div>
                    </div>
                  </div>

                  {/* Form Input: Phone Number */}
                  <div>
                    <label className="block text-xs font-semibold text-zinc-700 dark:text-zinc-300 mb-1.5">
                      Phone Number
                    </label>
                    <div className="relative">
                      <div className="absolute inset-y-0 left-0 pl-3.5 flex items-center pointer-events-none text-zinc-400 dark:text-zinc-500">
                        <Phone className="w-4 h-4" />
                      </div>
                      <input
                        type="tel"
                        value={phoneNumber}
                        onChange={(e) => setPhoneNumber(e.target.value)}
                        placeholder="+91 98765 43210"
                        className="w-full pl-10 pr-3.5 py-2.5 text-sm bg-zinc-50/70 dark:bg-[#16181d] text-zinc-900 dark:text-zinc-100 placeholder-zinc-400 dark:placeholder-zinc-500 border border-zinc-200 dark:border-white/[0.08] rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-500/20 focus:border-indigo-500 dark:focus:border-indigo-500 transition"
                      />
                    </div>
                  </div>

                  {/* Security & Password Card */}
                  <div className="p-4 rounded-2xl bg-zinc-50/70 dark:bg-white/[0.02] border border-zinc-200/80 dark:border-white/[0.06] space-y-3">
                    <div className="flex items-center justify-between">
                      <div className="flex items-center gap-2.5">
                        <div className="w-8 h-8 rounded-xl bg-indigo-50 dark:bg-indigo-950/40 border border-indigo-200/60 dark:border-indigo-800/60 flex items-center justify-center text-indigo-600 dark:text-indigo-400">
                          <KeyRound className="w-4 h-4" />
                        </div>
                        <div>
                          <div className="text-xs font-bold text-zinc-900 dark:text-zinc-100">
                            Password & Security
                          </div>
                          <div className="text-[11px] text-zinc-500 dark:text-zinc-400">
                            {showPasswordSection ? 'Updating sign-in credentials' : 'Keep your account secure'}
                          </div>
                        </div>
                      </div>
                      <button
                        type="button"
                        onClick={() => {
                          setShowPasswordSection(!showPasswordSection);
                          if (showPasswordSection) {
                            setCurrentPassword('');
                            setNewPassword('');
                            setConfirmPassword('');
                          }
                        }}
                        className={`text-xs font-semibold px-3 py-1.5 rounded-xl transition cursor-pointer ${
                          showPasswordSection
                            ? 'bg-zinc-200/80 dark:bg-white/10 text-zinc-700 dark:text-zinc-300 hover:bg-zinc-300 dark:hover:bg-white/20'
                            : 'bg-white dark:bg-[#1a1c22] text-indigo-600 dark:text-indigo-400 border border-zinc-200 dark:border-white/10 hover:bg-indigo-50 dark:hover:bg-indigo-950/30'
                        }`}
                      >
                        {showPasswordSection ? 'Cancel' : 'Change Password'}
                      </button>
                    </div>

                    {showPasswordSection && (
                      <div className="pt-3 border-t border-zinc-200/60 dark:border-white/[0.06] space-y-3 animate-in fade-in duration-200">
                        {/* Current Password */}
                        <div>
                          <label className="block text-[11px] font-semibold text-zinc-700 dark:text-zinc-300 mb-1">
                            Current Password <span className="text-rose-500">*</span>
                          </label>
                          <div className="relative">
                            <input
                              type={showCurrentPass ? 'text' : 'password'}
                              value={currentPassword}
                              onChange={(e) => setCurrentPassword(e.target.value)}
                              placeholder="Enter current password"
                              className="w-full px-3 py-2 pr-9 text-xs bg-white dark:bg-[#141518] text-zinc-900 dark:text-zinc-100 border border-zinc-200 dark:border-white/[0.08] rounded-xl focus:outline-none focus:ring-1 focus:ring-indigo-500"
                            />
                            <button
                              type="button"
                              onClick={() => setShowCurrentPass(!showCurrentPass)}
                              className="absolute inset-y-0 right-0 pr-3 flex items-center text-zinc-400 hover:text-zinc-600 dark:hover:text-zinc-200"
                            >
                              {showCurrentPass ? <EyeOff className="w-3.5 h-3.5" /> : <Eye className="w-3.5 h-3.5" />}
                            </button>
                          </div>
                        </div>

                        {/* New Password */}
                        <div>
                          <label className="block text-[11px] font-semibold text-zinc-700 dark:text-zinc-300 mb-1">
                            New Password <span className="text-rose-500">*</span>
                          </label>
                          <div className="relative">
                            <input
                              type={showNewPass ? 'text' : 'password'}
                              value={newPassword}
                              onChange={(e) => setNewPassword(e.target.value)}
                              placeholder="Minimum 6 characters"
                              className="w-full px-3 py-2 pr-9 text-xs bg-white dark:bg-[#141518] text-zinc-900 dark:text-zinc-100 border border-zinc-200 dark:border-white/[0.08] rounded-xl focus:outline-none focus:ring-1 focus:ring-indigo-500"
                            />
                            <button
                              type="button"
                              onClick={() => setShowNewPass(!showNewPass)}
                              className="absolute inset-y-0 right-0 pr-3 flex items-center text-zinc-400 hover:text-zinc-600 dark:hover:text-zinc-200"
                            >
                              {showNewPass ? <EyeOff className="w-3.5 h-3.5" /> : <Eye className="w-3.5 h-3.5" />}
                            </button>
                          </div>
                        </div>

                        {/* Confirm Password */}
                        <div>
                          <label className="block text-[11px] font-semibold text-zinc-700 dark:text-zinc-300 mb-1">
                            Confirm New Password <span className="text-rose-500">*</span>
                          </label>
                          <div className="relative">
                            <input
                              type={showConfirmPass ? 'text' : 'password'}
                              value={confirmPassword}
                              onChange={(e) => setConfirmPassword(e.target.value)}
                              placeholder="Repeat new password"
                              className="w-full px-3 py-2 pr-9 text-xs bg-white dark:bg-[#141518] text-zinc-900 dark:text-zinc-100 border border-zinc-200 dark:border-white/[0.08] rounded-xl focus:outline-none focus:ring-1 focus:ring-indigo-500"
                            />
                            <button
                              type="button"
                              onClick={() => setShowConfirmPass(!showConfirmPass)}
                              className="absolute inset-y-0 right-0 pr-3 flex items-center text-zinc-400 hover:text-zinc-600 dark:hover:text-zinc-200"
                            >
                              {showConfirmPass ? <EyeOff className="w-3.5 h-3.5" /> : <Eye className="w-3.5 h-3.5" />}
                            </button>
                          </div>
                        </div>
                      </div>
                    )}
                  </div>

                  {/* Action Buttons: Sign Out & Save Changes */}
                  <div className="pt-3 flex items-center justify-between">
                    <button
                      type="button"
                      onClick={() => {
                        onClose();
                        logout();
                        navigate('/login');
                      }}
                      className="flex items-center gap-1.5 px-3.5 py-2 text-xs font-semibold text-rose-600 hover:text-rose-700 dark:text-rose-400 hover:bg-rose-50 dark:hover:bg-rose-950/40 rounded-xl transition cursor-pointer"
                    >
                      <LogOut className="w-3.5 h-3.5" />
                      <span>Sign Out</span>
                    </button>

                    <button
                      type="submit"
                      disabled={saving}
                      className="flex items-center gap-2 px-6 py-2.5 text-xs font-bold text-white bg-zinc-950 hover:bg-zinc-800 dark:bg-white dark:hover:bg-zinc-100 dark:text-zinc-950 rounded-xl shadow-xs disabled:opacity-50 transition cursor-pointer"
                    >
                      {saving ? (
                        <>
                          <Loader2 className="w-3.5 h-3.5 animate-spin" />
                          <span>Saving Changes...</span>
                        </>
                      ) : (
                        <>
                          <Check className="w-3.5 h-3.5 stroke-[2.5]" />
                          <span>Save Changes</span>
                        </>
                      )}
                    </button>
                  </div>
                </form>
              ) : (
                /* Guest State Card */
                <div className="text-center py-10 px-5 rounded-3xl bg-zinc-50/80 dark:bg-white/[0.02] border border-zinc-200/80 dark:border-white/[0.06]">
                  <div className="w-14 h-14 rounded-2xl bg-gradient-to-tr from-sky-500 to-indigo-600 text-white flex items-center justify-center mx-auto mb-4 shadow-sm ring-4 ring-sky-500/10 dark:ring-indigo-500/20">
                    <User className="w-7 h-7" />
                  </div>
                  <h3 className="text-base font-bold text-zinc-900 dark:text-zinc-100 mb-1.5">
                    Sign in to customize your profile
                  </h3>
                  <p className="text-xs text-zinc-500 dark:text-zinc-400 max-w-sm mx-auto mb-5 leading-relaxed">
                    You are currently using CityReporter as a guest. Sign in to update your name, contact phone number, and manage password security.
                  </p>
                  <div className="flex items-center justify-center gap-2.5">
                    <Link
                      to="/login"
                      onClick={onClose}
                      className="inline-flex items-center gap-1.5 px-4 py-2 text-xs font-bold text-white bg-zinc-950 hover:bg-zinc-800 dark:bg-white dark:hover:bg-zinc-100 dark:text-zinc-950 rounded-xl transition shadow-xs"
                    >
                      <LogIn className="w-3.5 h-3.5" />
                      <span>Sign In</span>
                    </Link>
                    <Link
                      to="/register"
                      onClick={onClose}
                      className="inline-flex items-center gap-1.5 px-4 py-2 text-xs font-bold text-zinc-700 dark:text-zinc-200 bg-white dark:bg-[#1a1c22] hover:bg-zinc-100 dark:hover:bg-white/[0.08] border border-zinc-200 dark:border-white/10 rounded-xl transition shadow-2xs"
                    >
                      <span>Create Account</span>
                    </Link>
                  </div>
                </div>
              )}
            </div>
          )}

          {/* TAB 2: APPEARANCE & THEME */}
          {activeTab === 'appearance' && (
            <div className="space-y-4">
              <div>
                <div className="flex items-center justify-between mb-1.5">
                  <h3 className="text-xs font-bold uppercase tracking-wider text-zinc-700 dark:text-zinc-300">
                    Interface Theme
                  </h3>
                  <span className="text-[10px] font-semibold px-2 py-0.5 rounded-full bg-indigo-50 dark:bg-indigo-950/60 text-indigo-700 dark:text-indigo-300 border border-indigo-200 dark:border-indigo-800">
                    {theme === 'dark' ? 'Dark Mode Active' : 'Light Mode Active'}
                  </span>
                </div>
                <p className="text-xs text-zinc-500 dark:text-zinc-400 mb-4">
                  Choose how CityReporter looks across municipal dashboards, maps, and reports.
                </p>

                {/* Light / Dark Mode Cards */}
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
                  {/* Light Mode Card */}
                  <button
                    type="button"
                    onClick={() => setTheme('light')}
                    className={`relative p-4 rounded-2xl border-2 text-left transition-all cursor-pointer flex flex-col justify-between ${
                      theme === 'light'
                        ? 'border-sky-500 bg-sky-50/50 dark:bg-sky-950/30 shadow-xs'
                        : 'border-zinc-200/80 dark:border-white/[0.08] bg-zinc-50/50 dark:bg-white/[0.02] hover:border-zinc-300 dark:hover:border-white/20'
                    }`}
                  >
                    {theme === 'light' && (
                      <div className="absolute top-3 right-3 w-5 h-5 rounded-full bg-sky-600 text-white flex items-center justify-center shadow-xs">
                        <Check className="w-3 h-3 stroke-[3]" />
                      </div>
                    )}
                    <div>
                      {/* Mini Light Mode Wireframe Preview */}
                      <div className="w-full h-16 rounded-xl bg-white border border-slate-200 p-2 shadow-2xs mb-3 flex flex-col justify-between">
                        <div className="flex items-center justify-between border-b border-slate-100 pb-1">
                          <div className="w-12 h-1.5 bg-slate-300 rounded"></div>
                          <div className="w-4 h-1.5 bg-sky-500 rounded"></div>
                        </div>
                        <div className="flex gap-1.5">
                          <div className="w-1/3 h-6 bg-slate-100 rounded"></div>
                          <div className="w-2/3 h-6 bg-slate-50 border border-slate-100 rounded"></div>
                        </div>
                      </div>

                      <div className="flex items-center gap-2 mb-1">
                        <div className="w-6 h-6 rounded-lg bg-amber-100 text-amber-600 flex items-center justify-center">
                          <Sun className="w-3.5 h-3.5" />
                        </div>
                        <span className="text-xs font-bold text-zinc-900 dark:text-zinc-100">Light Mode</span>
                      </div>
                      <p className="text-[11px] text-zinc-500 dark:text-zinc-400 leading-snug">
                        High-contrast, clean daylight view optimized for office reading and sunlight.
                      </p>
                    </div>
                  </button>

                  {/* Dark Mode Card */}
                  <button
                    type="button"
                    onClick={() => setTheme('dark')}
                    className={`relative p-4 rounded-2xl border-2 text-left transition-all cursor-pointer flex flex-col justify-between ${
                      theme === 'dark'
                        ? 'border-indigo-500 bg-indigo-50/50 dark:bg-indigo-950/30 shadow-xs'
                        : 'border-zinc-200/80 dark:border-white/[0.08] bg-zinc-50/50 dark:bg-white/[0.02] hover:border-zinc-300 dark:hover:border-white/20'
                    }`}
                  >
                    {theme === 'dark' && (
                      <div className="absolute top-3 right-3 w-5 h-5 rounded-full bg-indigo-600 text-white flex items-center justify-center shadow-xs">
                        <Check className="w-3 h-3 stroke-[3]" />
                      </div>
                    )}
                    <div>
                      {/* Mini Dark Mode Wireframe Preview */}
                      <div className="w-full h-16 rounded-xl bg-[#141519] border border-white/10 p-2 shadow-2xs mb-3 flex flex-col justify-between">
                        <div className="flex items-center justify-between border-b border-white/[0.06] pb-1">
                          <div className="w-12 h-1.5 bg-zinc-600 rounded"></div>
                          <div className="w-4 h-1.5 bg-indigo-500 rounded"></div>
                        </div>
                        <div className="flex gap-1.5">
                          <div className="w-1/3 h-6 bg-white/[0.06] rounded"></div>
                          <div className="w-2/3 h-6 bg-white/[0.03] border border-white/[0.06] rounded"></div>
                        </div>
                      </div>

                      <div className="flex items-center gap-2 mb-1">
                        <div className="w-6 h-6 rounded-lg bg-indigo-950/60 text-indigo-400 flex items-center justify-center">
                          <Moon className="w-3.5 h-3.5" />
                        </div>
                        <span className="text-xs font-bold text-zinc-900 dark:text-zinc-100">Dark Mode</span>
                      </div>
                      <p className="text-[11px] text-zinc-500 dark:text-zinc-400 leading-snug">
                        Low-glare OLED dark theme with enhanced night-time contrast and battery savings.
                      </p>
                    </div>
                  </button>
                </div>
              </div>
            </div>
          )}
        </div>

        {/* Footer */}
        <div className="px-6 py-3.5 border-t border-zinc-100 dark:border-white/[0.06] flex items-center justify-end shrink-0 bg-zinc-50/50 dark:bg-[#111215]">
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 text-xs font-semibold text-zinc-700 dark:text-zinc-200 bg-white dark:bg-[#1c1e24] hover:bg-zinc-100 dark:hover:bg-white/[0.08] border border-zinc-200/80 dark:border-white/[0.08] rounded-xl shadow-2xs transition cursor-pointer"
          >
            Close
          </button>
        </div>
      </div>
    </div>
  );
};

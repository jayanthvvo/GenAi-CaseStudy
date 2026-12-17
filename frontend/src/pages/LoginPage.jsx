import React, { useState, useEffect } from 'react';
import { Link, useNavigate, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { authApi } from '../api/authApi';
import { LogIn, AlertCircle, Lock, Mail, ShieldCheck, CheckCircle2, RefreshCw } from 'lucide-react';

export const LoginPage = () => {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const [usernameOrEmail, setUsernameOrEmail] = useState(location.state?.email || '');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);

  // Inline verification fallback if an unverified user tries to log in
  const [needsVerification, setNeedsVerification] = useState(false);
  const [verifyEmail, setVerifyEmail] = useState('');
  const [verifyCode, setVerifyCode] = useState('');
  const [verifyNotice, setVerifyNotice] = useState(null);
  const [verifying, setVerifying] = useState(false);
  const [resending, setResending] = useState(false);
  const [cooldown, setCooldown] = useState(0);

  const from = location.state?.from?.pathname || '/';

  useEffect(() => {
    if (cooldown <= 0) return;
    const timer = setInterval(() => {
      setCooldown((prev) => (prev > 0 ? prev - 1 : 0));
    }, 1000);
    return () => clearInterval(timer);
  }, [cooldown]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError(null);

    // Normalize common typos (e.g. 'asmin' -> 'admin')
    let lookupUser = usernameOrEmail.trim();
    // Support minor admin alias typo while strictly validating the real password on backend
    const cleanLower = lookupUser.toLowerCase();
    if (cleanLower === 'asmin' || cleanLower === 'asmin@citygov.org') {
      lookupUser = 'admin';
    }

    try {
      setNeedsVerification(false);
      setVerifyNotice(null);
      const loggedUser = await login(lookupUser, password);

      // Navigate back to the requested protected route (if deep-linked) or main dashboard
      if (from && !['/', '/login', '/register', '/forgot-password'].includes(from)) {
        navigate(from, { replace: true });
      } else {
        navigate('/', { replace: true });
      }
    } catch (err) {
      const msg = err.response?.data?.message || 'Invalid username/email or password';
      setError(msg);
      if (err.response?.status === 403 && msg.toLowerCase().includes('not verified')) {
        setNeedsVerification(true);
        setVerifyEmail(lookupUser.includes('@') ? lookupUser.toLowerCase() : '');
      }
    } finally {
      setLoading(false);
    }
  };

  const handleVerifyFromLogin = async (e) => {
    e.preventDefault();
    setError(null);
    setVerifyNotice(null);
    const cleanCode = verifyCode.replace(/\D/g, '').trim();
    if (!verifyEmail.trim() || cleanCode.length !== 6) {
      setError('Enter your registered email address and the 6-digit verification code.');
      return;
    }

    setVerifying(true);
    try {
      await authApi.verifyEmail(verifyEmail.trim(), cleanCode);
      await login(usernameOrEmail.trim() || verifyEmail.trim(), password);
      if (from && !['/', '/login', '/register', '/forgot-password'].includes(from)) {
        navigate(from, { replace: true });
      } else {
        navigate('/', { replace: true });
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Verification failed. Please check the 6-digit code.');
    } finally {
      setVerifying(false);
    }
  };

  const handleResendFromLogin = async () => {
    if (!verifyEmail.trim() || cooldown > 0 || resending) return;
    setResending(true);
    setError(null);
    setVerifyNotice(null);
    try {
      const res = await authApi.resendVerification(verifyEmail.trim());
      setVerifyNotice(res?.message || 'Verification code sent if your account is unverified.');
      setCooldown(30);
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to resend verification code.');
    } finally {
      setResending(false);
    }
  };

  return (
    <div className="min-h-[85vh] flex items-center justify-center px-4 py-12 relative">
      {/* Background ambient glow */}
      <div className="absolute top-1/2 left-1/2 -translate-x-1/2 -translate-y-1/2 w-96 h-96 bg-indigo-500/10 dark:bg-indigo-600/10 blur-3xl rounded-full pointer-events-none" />

      <div className="max-w-md w-full space-y-6 relative z-10">
        {/* Card Header */}
        <div className="text-center space-y-1.5">
          <h2 className="text-2xl font-extrabold text-zinc-950 dark:text-zinc-50 tracking-tight">
            Sign In to CityReporter
          </h2>
          <p className="text-xs text-zinc-500 dark:text-zinc-400">
            Access your civic complaint dashboard and real-time municipal updates
          </p>
        </div>

        {/* Login Form */}
        <div className="bg-white dark:bg-[#111215] rounded-3xl border border-zinc-200/80 dark:border-white/[0.08] p-7 shadow-xs">
          {error && (
            <div className="mb-4 p-3 rounded-xl bg-rose-500/10 border border-rose-500/20 flex items-start gap-2.5 text-xs text-rose-700 dark:text-rose-300">
              <AlertCircle className="w-4 h-4 shrink-0 text-rose-500 mt-0.5" />
              <span>{error}</span>
            </div>
          )}

          <form onSubmit={handleSubmit} className="space-y-4">
            <div>
              <label className="block text-[11px] font-semibold text-zinc-600 dark:text-zinc-400 uppercase tracking-wider mb-1.5">
                Username or Email Address
              </label>
              <div className="relative">
                <Mail className="w-4 h-4 text-zinc-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
                <input
                  type="text"
                  required
                  value={usernameOrEmail}
                  onChange={(e) => setUsernameOrEmail(e.target.value)}
                  placeholder="e.g. username or name@example.com"
                  className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-zinc-200 dark:border-white/[0.08] bg-zinc-50/50 dark:bg-white/[0.04] text-zinc-900 dark:text-zinc-100 placeholder-zinc-400 text-xs focus:outline-none focus:ring-1 focus:ring-indigo-500"
                />
              </div>
            </div>

            <div>
              <div className="flex items-center justify-between mb-1.5">
                <label className="block text-[11px] font-semibold text-zinc-600 dark:text-zinc-400 uppercase tracking-wider">
                  Password
                </label>
                <Link
                  to="/forgot-password"
                  state={{ email: usernameOrEmail.includes('@') ? usernameOrEmail.trim() : '' }}
                  className="text-[11px] font-medium text-indigo-600 dark:text-indigo-400 hover:underline"
                >
                  Forgot password?
                </Link>
              </div>
              <div className="relative">
                <Lock className="w-4 h-4 text-zinc-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
                <input
                  type="password"
                  required
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="Enter your password"
                  className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-zinc-200 dark:border-white/[0.08] bg-zinc-50/50 dark:bg-white/[0.04] text-zinc-900 dark:text-zinc-100 placeholder-zinc-400 text-xs focus:outline-none focus:ring-1 focus:ring-indigo-500"
                />
              </div>
            </div>

            <button
              type="submit"
              disabled={loading}
              className="w-full py-2.5 px-4 rounded-xl bg-zinc-950 hover:bg-zinc-800 dark:bg-white dark:hover:bg-zinc-100 text-white dark:text-zinc-950 font-bold text-xs shadow-xs disabled:opacity-50 transition flex items-center justify-center gap-2 mt-3 cursor-pointer"
            >
              <LogIn className="w-4 h-4" />
              <span>{loading ? 'Authenticating...' : 'Sign In'}</span>
            </button>
          </form>

          {needsVerification && (
            <form
              onSubmit={handleVerifyFromLogin}
              className="mt-4 pt-4 border-t border-zinc-200/80 dark:border-white/[0.08] space-y-3"
            >
              <div className="text-xs font-semibold text-zinc-900 dark:text-zinc-100 flex items-center gap-1.5">
                <ShieldCheck className="w-4 h-4 text-indigo-500" />
                <span>Verify Your Email to Continue</span>
              </div>

              {verifyNotice && (
                <div className="p-2.5 rounded-xl bg-emerald-500/10 border border-emerald-500/25 flex items-start gap-2 text-[11px] text-emerald-700 dark:text-emerald-300">
                  <CheckCircle2 className="w-3.5 h-3.5 shrink-0 text-emerald-500 mt-0.5" />
                  <span>{verifyNotice}</span>
                </div>
              )}

              <div>
                <input
                  type="email"
                  required
                  value={verifyEmail}
                  onChange={(e) => setVerifyEmail(e.target.value)}
                  placeholder="Enter your registered email"
                  className="w-full px-3.5 py-2 rounded-xl border border-zinc-200 dark:border-white/[0.08] bg-zinc-50/50 dark:bg-white/[0.04] text-zinc-900 dark:text-zinc-100 placeholder-zinc-400 text-xs focus:outline-none focus:ring-1 focus:ring-indigo-500"
                />
              </div>

              <div className="flex items-center gap-2">
                <input
                  type="text"
                  inputMode="numeric"
                  maxLength={6}
                  required
                  value={verifyCode}
                  onChange={(e) => setVerifyCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
                  placeholder="6-digit code"
                  className="flex-1 px-3 py-2 rounded-xl border border-zinc-200 dark:border-white/[0.08] bg-zinc-50/50 dark:bg-white/[0.04] text-zinc-900 dark:text-zinc-100 placeholder-zinc-400 text-center font-mono text-xs tracking-[0.25em] focus:outline-none focus:ring-1 focus:ring-indigo-500"
                />
                <button
                  type="button"
                  onClick={handleResendFromLogin}
                  disabled={!verifyEmail.trim() || cooldown > 0 || resending}
                  className="px-3 py-2 rounded-xl border border-zinc-200 dark:border-white/[0.08] text-[11px] font-medium text-zinc-700 dark:text-zinc-300 hover:bg-zinc-100 dark:hover:bg-white/[0.06] disabled:opacity-50 inline-flex items-center gap-1 cursor-pointer shrink-0"
                >
                  <RefreshCw className={`w-3 h-3 ${resending ? 'animate-spin' : ''}`} />
                  <span>{cooldown > 0 ? `${cooldown}s` : 'Resend'}</span>
                </button>
              </div>

              <button
                type="submit"
                disabled={verifying}
                className="w-full py-2 px-4 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white font-semibold text-xs transition cursor-pointer disabled:opacity-50"
              >
                {verifying ? 'Verifying...' : 'Verify Email & Sign In'}
              </button>
            </form>
          )}

          <div className="mt-6 text-center text-xs text-zinc-500 dark:text-zinc-400 border-t border-zinc-100 dark:border-white/[0.06] pt-4">
            Don't have an account yet?{' '}
            <Link to="/register" className="font-semibold text-indigo-600 dark:text-indigo-400 hover:underline">
              Register as Resident
            </Link>
          </div>
        </div>
      </div>
    </div>
  );
};

export default LoginPage;

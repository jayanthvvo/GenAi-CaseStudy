import React, { useState, useEffect } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { authApi } from '../api/authApi';
import {
  UserPlus,
  AlertCircle,
  Sparkles,
  User,
  Mail,
  Lock,
  Phone,
  ArrowRight,
  CheckCircle2,
  RefreshCw,
  ShieldCheck,
} from 'lucide-react';

export const RegisterPage = () => {
  const { register, login } = useAuth();
  const navigate = useNavigate();

  const [step, setStep] = useState('details'); // 'details' | 'verify'
  const [fullName, setFullName] = useState('');
  const [username, setUsername] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [phoneNumber, setPhoneNumber] = useState('');

  const [verificationCode, setVerificationCode] = useState('');
  const [cooldown, setCooldown] = useState(0);
  const [resending, setResending] = useState(false);
  const [infoMessage, setInfoMessage] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);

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
    setInfoMessage(null);

    const cleanEmail = email.trim().toLowerCase();
    const derivedUsername = username.trim() || (cleanEmail.includes('@') ? cleanEmail.split('@')[0].trim() : '');

    try {
      const res = await register(fullName, cleanEmail, password, phoneNumber, derivedUsername);
      setEmail(cleanEmail);
      setVerificationCode('');
      setCooldown(30);
      setInfoMessage(
        res?.message || `Verification code sent to ${cleanEmail}. Check your inbox and enter the 6-digit code.`
      );
      setStep('verify');
    } catch (err) {
      const errorMsg = err.response?.data?.message || err.message || '';
      if (
        err.response?.status === 409 ||
        errorMsg.toLowerCase().includes('already exists') ||
        errorMsg.toLowerCase().includes('already registered') ||
        errorMsg.toLowerCase().includes('already taken') ||
        errorMsg.toLowerCase().includes('duplicate')
      ) {
        setError('User already exists! An account with this username or email is already registered.');
      } else {
        setError(errorMsg || 'Registration failed. Please check your details.');
      }
    } finally {
      setLoading(false);
    }
  };

  const handleVerifyEmail = async (e) => {
    e.preventDefault();
    setError(null);
    setInfoMessage(null);

    const cleanCode = verificationCode.replace(/\D/g, '').trim();
    if (cleanCode.length !== 6) {
      setError('Please enter the 6-digit verification code sent to your email.');
      return;
    }

    setLoading(true);
    try {
      await authApi.verifyEmail(email, cleanCode);
      await login(email, password);
      navigate('/', { replace: true });
    } catch (err) {
      setError(err.response?.data?.message || 'Verification failed. Please check your 6-digit code and try again.');
    } finally {
      setLoading(false);
    }
  };

  const handleResendCode = async () => {
    if (cooldown > 0 || resending) return;
    setResending(true);
    setError(null);
    setInfoMessage(null);
    try {
      const res = await authApi.resendVerification(email);
      setInfoMessage(res?.message || `A new verification code has been sent to ${email}.`);
      setCooldown(30);
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to resend verification code.');
    } finally {
      setResending(false);
    }
  };

  return (
    <div className="min-h-[85vh] flex items-center justify-center px-4 py-12 relative">
      <div className="max-w-md w-full space-y-6 relative z-10">
        {/* Header */}
        <div className="text-center space-y-1.5">
          <div className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-[11px] font-mono font-medium border border-zinc-200 dark:border-white/10 bg-zinc-100/80 dark:bg-white/[0.04] text-zinc-600 dark:text-zinc-300">
            <Sparkles className="w-3.5 h-3.5 text-indigo-500" />
            <span>Bengaluru Resident Citizen Hub</span>
          </div>
          <h2 className="text-2xl font-extrabold text-zinc-950 dark:text-zinc-50 tracking-tight">
            {step === 'details' ? 'Create Resident Account' : 'Verify Your Email'}
          </h2>
          <p className="text-xs text-zinc-500 dark:text-zinc-400">
            {step === 'details'
              ? "Join Bengaluru's civic resolution network to log complaints & track repairs"
              : `Enter the 6-digit verification code sent to ${email}`}
          </p>
        </div>

        {/* Form Container */}
        <div className="bg-white/80 dark:bg-[#111215]/90 border border-zinc-200/80 dark:border-white/[0.08] rounded-2xl p-6 sm:p-8 shadow-sm backdrop-blur-md">
          {error && (
            <div className={`mb-4 p-3.5 rounded-xl border flex items-start justify-between gap-2.5 text-xs ${
              error.toLowerCase().includes('already exists')
                ? 'bg-amber-500/10 border-amber-500/30 text-amber-800 dark:text-amber-200'
                : 'bg-rose-50 dark:bg-rose-950/40 border-rose-200 dark:border-rose-900/60 text-rose-700 dark:text-rose-300'
            }`}>
              <div className="flex items-start gap-2.5">
                <AlertCircle className={`w-4 h-4 shrink-0 mt-0.5 ${
                  error.toLowerCase().includes('already exists') ? 'text-amber-600 dark:text-amber-400' : 'text-rose-500'
                }`} />
                <div>
                  {error.toLowerCase().includes('already exists') && (
                    <strong className="block font-bold text-amber-900 dark:text-amber-100 mb-0.5">
                      User Already Exists
                    </strong>
                  )}
                  <span>{error}</span>
                </div>
              </div>
              {error.toLowerCase().includes('already exists') && (
                <Link
                  to="/login"
                  className="shrink-0 px-3 py-1.5 rounded-lg bg-amber-600 hover:bg-amber-700 text-white font-semibold text-[11px] shadow-xs transition"
                >
                  Sign In &rarr;
                </Link>
              )}
            </div>
          )}

          {infoMessage && (
            <div className="mb-4 p-3 rounded-xl bg-emerald-500/10 border border-emerald-500/25 flex items-start gap-2.5 text-xs text-emerald-700 dark:text-emerald-300">
              <CheckCircle2 className="w-4 h-4 shrink-0 text-emerald-500 mt-0.5" />
              <span>{infoMessage}</span>
            </div>
          )}

          {step === 'details' ? (
            <form onSubmit={handleSubmit} className="space-y-4">
              <div>
                <label className="block text-[11px] font-mono font-semibold text-zinc-600 dark:text-zinc-400 uppercase tracking-wider mb-1.5">
                  Full Name
                </label>
                <div className="relative">
                  <User className="w-4 h-4 text-zinc-400 absolute left-3.5 top-1/2 -translate-y-1/2 pointer-events-none" />
                  <input
                    type="text"
                    required
                    value={fullName}
                    onChange={(e) => setFullName(e.target.value)}
                    placeholder="e.g. Jayanth"
                    className="w-full pl-10 pr-3.5 py-2.5 rounded-xl border border-zinc-200 dark:border-white/10 bg-zinc-50/50 dark:bg-white/[0.03] text-zinc-900 dark:text-zinc-100 placeholder-zinc-400 dark:placeholder-zinc-500 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500 focus:bg-white dark:focus:bg-[#16181d] transition"
                  />
                </div>
              </div>

              <div>
                <label className="block text-[11px] font-mono font-semibold text-zinc-600 dark:text-zinc-400 uppercase tracking-wider mb-1.5">
                  Username (Optional)
                </label>
                <div className="relative">
                  <User className="w-4 h-4 text-zinc-400 absolute left-3.5 top-1/2 -translate-y-1/2 pointer-events-none" />
                  <input
                    type="text"
                    value={username}
                    onChange={(e) => setUsername(e.target.value)}
                    placeholder="e.g. jayanth (defaults to email handle)"
                    className="w-full pl-10 pr-3.5 py-2.5 rounded-xl border border-zinc-200 dark:border-white/10 bg-zinc-50/50 dark:bg-white/[0.03] text-zinc-900 dark:text-zinc-100 placeholder-zinc-400 dark:placeholder-zinc-500 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500 focus:bg-white dark:focus:bg-[#16181d] transition"
                  />
                </div>
              </div>

              <div>
                <label className="block text-[11px] font-mono font-semibold text-zinc-600 dark:text-zinc-400 uppercase tracking-wider mb-1.5">
                  Email Address
                </label>
                <div className="relative">
                  <Mail className="w-4 h-4 text-zinc-400 absolute left-3.5 top-1/2 -translate-y-1/2 pointer-events-none" />
                  <input
                    type="email"
                    required
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    placeholder="citizen@example.com"
                    className="w-full pl-10 pr-3.5 py-2.5 rounded-xl border border-zinc-200 dark:border-white/10 bg-zinc-50/50 dark:bg-white/[0.03] text-zinc-900 dark:text-zinc-100 placeholder-zinc-400 dark:placeholder-zinc-500 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500 focus:bg-white dark:focus:bg-[#16181d] transition"
                  />
                </div>
              </div>

              <div>
                <label className="block text-[11px] font-mono font-semibold text-zinc-600 dark:text-zinc-400 uppercase tracking-wider mb-1.5">
                  Password
                </label>
                <div className="relative">
                  <Lock className="w-4 h-4 text-zinc-400 absolute left-3.5 top-1/2 -translate-y-1/2 pointer-events-none" />
                  <input
                    type="password"
                    required
                    minLength={6}
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    placeholder="Minimum 6 characters"
                    className="w-full pl-10 pr-3.5 py-2.5 rounded-xl border border-zinc-200 dark:border-white/10 bg-zinc-50/50 dark:bg-white/[0.03] text-zinc-900 dark:text-zinc-100 placeholder-zinc-400 dark:placeholder-zinc-500 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500 focus:bg-white dark:focus:bg-[#16181d] transition"
                  />
                </div>
              </div>

              <div>
                <label className="block text-[11px] font-mono font-semibold text-zinc-600 dark:text-zinc-400 uppercase tracking-wider mb-1.5">
                  Phone Number (Optional)
                </label>
                <div className="relative">
                  <Phone className="w-4 h-4 text-zinc-400 absolute left-3.5 top-1/2 -translate-y-1/2 pointer-events-none" />
                  <input
                    type="tel"
                    value={phoneNumber}
                    onChange={(e) => setPhoneNumber(e.target.value)}
                    placeholder="+91 98765 43210"
                    className="w-full pl-10 pr-3.5 py-2.5 rounded-xl border border-zinc-200 dark:border-white/10 bg-zinc-50/50 dark:bg-white/[0.03] text-zinc-900 dark:text-zinc-100 placeholder-zinc-400 dark:placeholder-zinc-500 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500 focus:bg-white dark:focus:bg-[#16181d] transition"
                  />
                </div>
              </div>

              <button
                type="submit"
                disabled={loading}
                className="w-full py-2.5 px-4 rounded-xl bg-zinc-900 hover:bg-zinc-800 dark:bg-white dark:hover:bg-zinc-100 text-white dark:text-zinc-900 font-semibold text-sm shadow-sm hover:shadow transition-all disabled:opacity-50 flex items-center justify-center gap-2 cursor-pointer mt-5"
              >
                <UserPlus className="w-4 h-4" />
                <span>{loading ? 'Sending Verification Code...' : 'Register & Verify Email'}</span>
                <ArrowRight className="w-4 h-4" />
              </button>
            </form>
          ) : (
            <form onSubmit={handleVerifyEmail} className="space-y-4">
              <div>
                <div className="flex items-center justify-between mb-1.5">
                  <label className="block text-[11px] font-mono font-semibold text-zinc-600 dark:text-zinc-400 uppercase tracking-wider">
                    6-Digit Verification Code
                  </label>
                  <button
                    type="button"
                    onClick={handleResendCode}
                    disabled={cooldown > 0 || resending}
                    className="inline-flex items-center gap-1 text-[11px] font-medium text-indigo-600 dark:text-indigo-400 hover:underline disabled:text-zinc-400 disabled:no-underline cursor-pointer"
                  >
                    <RefreshCw className={`w-3 h-3 ${resending ? 'animate-spin' : ''}`} />
                    <span>{cooldown > 0 ? `Resend in ${cooldown}s` : 'Resend code'}</span>
                  </button>
                </div>
                <input
                  type="text"
                  inputMode="numeric"
                  autoComplete="one-time-code"
                  maxLength={6}
                  required
                  value={verificationCode}
                  onChange={(e) => setVerificationCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
                  placeholder="000000"
                  className="w-full px-4 py-2.5 rounded-xl border border-zinc-200 dark:border-white/10 bg-zinc-50/50 dark:bg-white/[0.03] text-zinc-900 dark:text-zinc-100 placeholder-zinc-400 text-center font-mono text-base tracking-[0.35em] focus:outline-none focus:ring-2 focus:ring-indigo-500 transition"
                />
              </div>

              <button
                type="submit"
                disabled={loading}
                className="w-full py-2.5 px-4 rounded-xl bg-zinc-900 hover:bg-zinc-800 dark:bg-white dark:hover:bg-zinc-100 text-white dark:text-zinc-900 font-semibold text-sm shadow-sm hover:shadow transition-all disabled:opacity-50 flex items-center justify-center gap-2 cursor-pointer"
              >
                <ShieldCheck className="w-4 h-4" />
                <span>{loading ? 'Verifying Code...' : 'Verify Email & Sign In'}</span>
              </button>

              <button
                type="button"
                onClick={() => {
                  setStep('details');
                  setError(null);
                  setInfoMessage(null);
                }}
                className="w-full py-1.5 text-xs text-zinc-500 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-100 transition cursor-pointer"
              >
                Edit registration details / change email
              </button>
            </form>
          )}

          <div className="mt-6 text-center text-xs text-zinc-500 dark:text-zinc-400 border-t border-zinc-100 dark:border-white/[0.06] pt-4">
            Already have an account?{' '}
            <Link to="/login" className="font-semibold text-indigo-600 dark:text-indigo-400 hover:underline">
              Sign In
            </Link>
          </div>
        </div>
      </div>
    </div>
  );
};

export default RegisterPage;

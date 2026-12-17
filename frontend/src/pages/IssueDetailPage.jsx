import React, { useState, useEffect, useMemo } from 'react';
import { useParams, useNavigate, useLocation } from 'react-router-dom';
import { adminApi } from '../api/adminApi';
import { issueApi } from '../api/issueApi';
import { workflowApi } from '../api/workflowApi';
import { socialApi } from '../api/socialApi';
import { mediaApi } from '../api/mediaApi';
import { staffApi } from '../api/staffApi';
import { useAuth } from '../context/AuthContext';
import { StatusBadge } from '../components/StatusBadge';
import { PriorityBadge } from '../components/PriorityBadge';
import { SlaTimerBadge } from '../components/SlaTimerBadge';
import { EvidenceViewer } from '../components/EvidenceViewer';
import { StatusTimeline } from '../components/StatusTimeline';
import { IssueMap } from '../components/IssueMap';
import { AdminDeleteIssueModal } from '../components/AdminDeleteIssueModal';
import { StaffStatusModal, getValidStaffNextStatuses } from '../components/StaffStatusModal';
import {
  ThumbsUp, MessageSquare, Send, CheckCircle2, RotateCcw, AlertTriangle,
  MapPin, Building, User, Calendar, ShieldAlert, ArrowLeft, RefreshCw, Lock,
  UserCheck, HardHat, UserPlus, Trash2
} from 'lucide-react';

export const IssueDetailPage = () => {
  const { id } = useParams();
  const navigate = useNavigate();
  const location = useLocation();
  const { user, isAuthenticated, isStaff, isAdmin } = useAuth();
  const returnTarget = location.state?.from;

  const [issue, setIssue] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  // Social state
  const [upvoting, setUpvoting] = useState(false);
  const [commentText, setCommentText] = useState('');
  const [isInternalNote, setIsInternalNote] = useState(false);
  const [submittingComment, setSubmittingComment] = useState(false);

  // Reopen Modal state
  const [showReopenModal, setShowReopenModal] = useState(false);
  const [reopenReason, setReopenReason] = useState('');
  const [reopenImageKey, setReopenImageKey] = useState(null);
  const [reopenUploading, setReopenUploading] = useState(false);
  const [verifying, setVerifying] = useState(false);
  const [claiming, setClaiming] = useState(false);

  const issueMapCenter = useMemo(() => {
    if (
      issue?.latitude != null &&
      issue?.longitude != null &&
      Number.isFinite(Number(issue.latitude)) &&
      Number.isFinite(Number(issue.longitude))
    ) {
      return [Number(issue.latitude), Number(issue.longitude)];
    }
    return null;
  }, [issue?.latitude, issue?.longitude]);

  // Admin Assign Modal state
  const [showAssignModal, setShowAssignModal] = useState(false);
  const [departments, setDepartments] = useState([]);
  const [users, setUsers] = useState([]);
  const [selectedDeptId, setSelectedDeptId] = useState('');
  const [selectedStaffId, setSelectedStaffId] = useState('');
  const [assignNotes, setAssignNotes] = useState('');
  const [deptStaffList, setDeptStaffList] = useState([]);
  const [showAllStaff, setShowAllStaff] = useState(false);
  const [assigning, setAssigning] = useState(false);
  const [showDeleteModal, setShowDeleteModal] = useState(false);
  const [showStatusModal, setShowStatusModal] = useState(false);

  const fetchIssue = async ({ silent = false } = {}) => {
    try {
      if (!silent) {
        setLoading(true);
      }
      const data = await issueApi.getIssueById(id);
      setIssue(data);
    } catch (err) {
      if (!silent) {
        setError(err.response?.data?.message || 'Failed to load issue');
      }
    } finally {
      if (!silent) {
        setLoading(false);
      }
    }
  };

  useEffect(() => {
    fetchIssue();
    const handleRemoteUpdate = () => fetchIssue({ silent: true });
    window.addEventListener('cityreporter:ticket-updated', handleRemoteUpdate);
    return () => window.removeEventListener('cityreporter:ticket-updated', handleRemoteUpdate);
  }, [id]);

  const handleToggleUpvote = async () => {
    if (!isAuthenticated) {
      navigate('/login');
      return;
    }
    try {
      setUpvoting(true);
      const res = await socialApi.toggleUpvote(id);
      setIssue((prev) => ({
        ...prev,
        hasUserUpvoted: res.hasUserUpvoted,
        upvoteCount: res.upvoteCount,
      }));
    } catch (err) {
      console.error('Failed to toggle upvote:', err);
    } finally {
      setUpvoting(false);
    }
  };

  const handleAddComment = async (e) => {
    e.preventDefault();
    if (!commentText.trim()) return;

    try {
      setSubmittingComment(true);
      const newComment = await socialApi.addComment(id, commentText.trim(), isInternalNote);
      setIssue((prev) => ({
        ...prev,
        comments: [...prev.comments, newComment],
      }));
      setCommentText('');
      setIsInternalNote(false);
    } catch (err) {
      alert(err.response?.data?.message || 'Failed to post comment');
    } finally {
      setSubmittingComment(false);
    }
  };

  const handleConfirmResolution = async () => {
    if (!window.confirm('Are you satisfied with the work and ready to confirm closure?')) return;
    try {
      setVerifying(true);
      const updated = await workflowApi.verifyResolution(id, 'CONFIRM', 'Resident confirmed resolution fix');
      setIssue(updated);
    } catch (err) {
      alert(err.response?.data?.message || 'Failed to confirm resolution');
    } finally {
      setVerifying(false);
    }
  };

  const handleReopenSubmit = async (e) => {
    e.preventDefault();
    if (!reopenReason.trim()) return;

    try {
      setVerifying(true);
      const updated = await workflowApi.verifyResolution(
        id,
        'REOPEN',
        reopenReason.trim(),
        reopenImageKey
      );
      setIssue(updated);
      setShowReopenModal(false);
      setReopenReason('');
      setReopenImageKey(null);
    } catch (err) {
      alert(err.response?.data?.message || 'Failed to reopen issue');
    } finally {
      setVerifying(false);
    }
  };

  const handleReopenImageUpload = async (e) => {
    const file = e.target.files[0];
    if (!file) return;
    try {
      setReopenUploading(true);
      const stored = await mediaApi.uploadFile(file);
      setReopenImageKey(stored.fileKey);
    } catch (err) {
      alert('Failed to upload image: ' + err.message);
    } finally {
      setReopenUploading(false);
    }
  };

  const handleClaimIssue = async () => {
    try {
      setClaiming(true);
      const updated = await staffApi.claimIssue(id);
      setIssue(updated);
      alert('Issue successfully claimed! You are now assigned to this ticket.');
    } catch (err) {
      alert(err.response?.data?.message || 'Failed to claim issue');
    } finally {
      setClaiming(false);
    }
  };

  const openAssignModal = async () => {
    if (
      issue?.assignedStaffId ||
      issue?.assignedStaffName ||
      ['RESOLVED', 'CLOSED', 'REJECTED'].includes(issue?.status)
    ) {
      return;
    }
    try {
      setShowAssignModal(true);
      let depts = departments;
      let allUsers = users;
      if (depts.length === 0 || allUsers.length === 0) {
        const [deptsData, usersData] = await Promise.all([
          adminApi.getDepartments(),
          adminApi.getUsers(),
        ]);
        depts = deptsData || [];
        allUsers = usersData || [];
        setDepartments(depts);
        setUsers(allUsers);
      }

      const initialDeptId = issue.departmentId || (depts[0]?.id || '');
      setSelectedDeptId(initialDeptId);
      setShowAllStaff(false);
      const staff = allUsers.filter((u) => u.role === 'ROLE_STAFF' && u.departmentId?.toString() === initialDeptId?.toString());
      setDeptStaffList(staff);
      setSelectedStaffId('');
      setAssignNotes('');
    } catch (err) {
      alert('Failed to load administrative metadata: ' + (err.response?.data?.message || err.message));
    }
  };

  const filterStaff = (deptId, showAll) => {
    if (showAll) {
      const allStaff = users.filter((u) => u.role === 'ROLE_STAFF' || u.role === 'ROLE_ADMIN');
      setDeptStaffList(allStaff);
    } else {
      const staff = users.filter((u) => u.role === 'ROLE_STAFF' && u.departmentId?.toString() === deptId?.toString());
      setDeptStaffList(staff);
    }
  };

  const handleDeptChange = (e) => {
    const deptId = e.target.value;
    setSelectedDeptId(deptId);
    filterStaff(deptId, showAllStaff);
    setSelectedStaffId('');
  };

  const handleToggleShowAllStaff = (e) => {
    const checked = e.target.checked;
    setShowAllStaff(checked);
    filterStaff(selectedDeptId, checked);
  };

  const handleAssignSubmit = async (e) => {
    e.preventDefault();
    if (!selectedDeptId) return;

    try {
      setAssigning(true);
      const updated = await workflowApi.assignStaff(
        id,
        Number(selectedDeptId),
        selectedStaffId ? Number(selectedStaffId) : null,
        assignNotes
      );
      setIssue(updated);
      setShowAssignModal(false);
      window.dispatchEvent(new CustomEvent('cityreporter:ticket-updated'));
      alert('Issue assigned successfully!');
    } catch (err) {
      alert(err.response?.data?.message || 'Assignment failed');
    } finally {
      setAssigning(false);
    }
  };

  if (loading) {
    return (
      <div className="min-h-[70vh] flex items-center justify-center">
        <RefreshCw className="w-8 h-8 animate-spin text-sky-600" />
      </div>
    );
  }

  if (error || !issue) {
    return (
      <div className="max-w-xl mx-auto py-16 px-4 text-center">
        <AlertTriangle className="w-12 h-12 text-rose-500 mx-auto mb-3" />
        <h2 className="text-lg font-bold text-slate-900 mb-2">Issue Not Found</h2>
        <p className="text-xs text-slate-500 mb-6">{error || 'This issue does not exist or has been removed.'}</p>
        <button
          onClick={() => navigate('/')}
          className="px-4 py-2 bg-slate-900 text-white rounded-xl text-xs font-semibold"
        >
          Return to Home
        </button>
      </div>
    );
  }

  const isResidentOwner = user?.id != null && user.id === issue.residentId;
  const showResidentActions = issue.status === 'RESOLVED' && isResidentOwner;

  return (
    <div className="max-w-6xl mx-auto px-4 py-8 space-y-8">
      {/* Back button */}
      <div>
        <button
          onClick={() => navigate(-1)}
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-500 hover:text-slate-900 transition"
        >
          <ArrowLeft className="w-3.5 h-3.5" />
          Back to Issues Feed
        </button>
      </div>

      {/* Main Header Card */}
      <div className="bg-white dark:bg-slate-900 rounded-3xl border border-slate-200 dark:border-slate-800 p-6 sm:p-8 shadow-sm">
        <div className="flex flex-col lg:flex-row lg:items-start justify-between gap-6">
          <div className="flex-1 space-y-3">
            <div className="flex flex-wrap items-center gap-2">
              <span className="text-xs font-mono font-bold bg-slate-100 dark:bg-slate-800 text-slate-700 dark:text-slate-300 px-2.5 py-1 rounded-lg">
                {issue.trackingNumber}
              </span>
              <StatusBadge status={issue.status} />
              <PriorityBadge priority={issue.priority} />
              <SlaTimerBadge
                isOverdue={issue.isOverdue}
                slaDeadline={issue.slaDeadline}
                remainingHours={issue.remainingSlaHours}
                status={issue.status}
              />
            </div>

            <h1 className="text-xl sm:text-2xl md:text-3xl font-extrabold text-slate-900 dark:text-slate-100 leading-tight">
              {issue.title}
            </h1>

            <div className="flex flex-wrap items-center gap-y-2 gap-x-4 text-xs text-slate-500 dark:text-slate-400">
              <span className="flex items-center gap-1.5">
                <Building className="w-3.5 h-3.5 text-slate-400" />
                {issue.departmentName || 'Department Pending'}
              </span>
              <span className="flex items-center gap-1.5">
                <User className="w-3.5 h-3.5 text-slate-400" />
                {issue.assignedStaffName ? (
                  <span>Assigned: <strong className="text-slate-700 dark:text-slate-300">{issue.assignedStaffName}</strong></span>
                ) : (
                  <span className="text-amber-700 dark:text-amber-300 font-semibold bg-amber-50 dark:bg-amber-950/60 px-2 py-0.5 rounded-full border border-amber-200 dark:border-amber-800">
                    Department Pool (Unassigned)
                  </span>
                )}
              </span>
              {issue.addressText && (
                <span className="flex items-center gap-1.5">
                  <MapPin className="w-3.5 h-3.5 text-slate-400" />
                  {issue.addressText}
                </span>
              )}
              <span className="flex items-center gap-1.5">
                <Calendar className="w-3.5 h-3.5 text-slate-400" />
                Reported {new Date(issue.createdAt).toLocaleDateString()}
              </span>
            </div>
          </div>

          {/* Upvote & Action Widget */}
          <div className="flex flex-row lg:flex-col items-center gap-3 shrink-0">
            <button
              onClick={handleToggleUpvote}
              disabled={upvoting}
              className={`flex items-center gap-2 px-5 py-2.5 rounded-xl text-xs font-bold transition shadow-sm ${
                issue.hasUserUpvoted
                  ? 'bg-sky-600 text-white shadow-sky-600/20 hover:bg-sky-700'
                  : 'bg-slate-50 dark:bg-slate-800 text-slate-700 dark:text-slate-300 border border-slate-200 dark:border-slate-700 hover:bg-slate-100 dark:hover:bg-slate-700'
              }`}
            >
              <ThumbsUp className={`w-4 h-4 ${issue.hasUserUpvoted ? 'text-white' : 'text-sky-600 dark:text-sky-400'}`} />
              <span>{issue.hasUserUpvoted ? 'Upvoted' : 'Support Issue'}</span>
              <span className="px-1.5 py-0.5 rounded-md bg-black/10 dark:bg-white/10 text-[11px]">
                {issue.upvoteCount}
              </span>
            </button>

            {/* Staff Action Buttons */}
            {isStaff &&
              !issue.assignedStaffId &&
              !['RESOLVED', 'CLOSED', 'REJECTED'].includes(issue.status) &&
              (!user?.departmentId || Number(user.departmentId) === Number(issue.departmentId)) && (
                <button
                  onClick={handleClaimIssue}
                  disabled={claiming}
                  className="flex items-center gap-1.5 px-4 py-2.5 rounded-xl text-xs font-bold bg-amber-500 hover:bg-amber-600 text-white shadow-sm transition"
                >
                  <UserCheck className="w-4 h-4" />
                  <span>{claiming ? 'Claiming...' : 'Claim Ticket'}</span>
                </button>
              )}

            {/* Admin Assign & Delete Buttons */}
            {isAdmin && (
              <>
                {!issue.assignedStaffId && !issue.assignedStaffName && !['RESOLVED', 'CLOSED', 'REJECTED'].includes(issue.status) && (
                  <button
                    onClick={openAssignModal}
                    className="flex items-center gap-1.5 px-4 py-2.5 rounded-xl text-xs font-bold bg-indigo-600 hover:bg-indigo-700 text-white shadow-sm transition cursor-pointer"
                  >
                    <UserPlus className="w-4 h-4" />
                    <span>Assign to Staff</span>
                  </button>
                )}
                <button
                  onClick={() => setShowDeleteModal(true)}
                  className="flex items-center gap-1.5 px-4 py-2.5 rounded-xl text-xs font-bold bg-rose-600 hover:bg-rose-700 text-white shadow-sm transition cursor-pointer"
                >
                  <Trash2 className="w-4 h-4" />
                  <span>Delete Issue</span>
                </button>
              </>
            )}

            {isStaff &&
              Number(issue.assignedStaffId) === Number(user?.id) &&
              getValidStaffNextStatuses(issue.status).length > 0 && (
                <button
                  onClick={() => setShowStatusModal(true)}
                  className="flex items-center gap-1.5 px-4 py-2.5 rounded-xl text-xs font-bold bg-indigo-600 hover:bg-indigo-700 text-white shadow-sm transition cursor-pointer"
                >
                  <RefreshCw className="w-4 h-4" />
                  <span>Update Status</span>
                </button>
              )}

            {isStaff && (issue.canUpdateStatus || Number(issue.assignedStaffId) === Number(user?.id)) && (
              <button
                onClick={() => navigate('/staff')}
                className="flex items-center gap-1.5 px-4 py-2.5 rounded-xl text-xs font-bold bg-slate-800 hover:bg-slate-900 dark:bg-slate-700 dark:hover:bg-slate-600 text-white shadow-sm transition cursor-pointer"
              >
                <HardHat className="w-4 h-4" />
                <span>Staff Workspace</span>
              </button>
            )}
          </div>
        </div>

        {/* Resident Verification Alert (If RESOLVED) */}
        {showResidentActions && (
          <div className="mt-6 p-5 rounded-2xl bg-emerald-50 dark:bg-emerald-950/60 border border-emerald-200 dark:border-emerald-800 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
            <div>
              <h3 className="text-sm font-bold text-emerald-950 dark:text-emerald-200 flex items-center gap-2">
                <CheckCircle2 className="w-4 h-4 text-emerald-600 dark:text-emerald-400" />
                Work Marked Resolved by Field Crew
              </h3>
              <p className="text-xs text-emerald-800 dark:text-emerald-300/90 mt-1">
                Please inspect the before & after evidence below. Confirm to permanently close the complaint or dispute within 7 days.
              </p>
            </div>

            <div className="flex items-center gap-2 shrink-0">
              <button
                onClick={handleConfirmResolution}
                disabled={verifying}
                className="px-4 py-2 bg-emerald-600 hover:bg-emerald-700 text-white rounded-xl text-xs font-bold shadow-sm transition"
              >
                Confirm Resolution (Close)
              </button>
              <button
                onClick={() => setShowReopenModal(true)}
                disabled={verifying}
                className="px-4 py-2 bg-white dark:bg-slate-800 hover:bg-rose-50 dark:hover:bg-rose-950/50 text-rose-700 dark:text-rose-300 border border-rose-300 dark:border-rose-800 rounded-xl text-xs font-bold transition"
              >
                Dispute & Reopen
              </button>
            </div>
          </div>
        )}

        {/* Issue Description */}
        <div className="mt-6 pt-6 border-t border-slate-100 dark:border-slate-800">
          <h2 className="text-xs font-bold uppercase tracking-wider text-slate-500 dark:text-slate-400 mb-2">
            Description
          </h2>
          <p className="text-sm text-slate-700 dark:text-slate-300 whitespace-pre-line leading-relaxed">
            {issue.description}
          </p>
        </div>
      </div>

      {/* Grid: Evidence Viewer & Map */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-8">
        <div className="lg:col-span-2 space-y-8">
          {/* Before/After Evidence Viewer */}
          <EvidenceViewer
            initialEvidence={issue.initialEvidence}
            reopenEvidence={issue.reopenEvidence}
            beforeImage={issue.beforeImage}
            afterImage={issue.afterImage}
            resolutionNotes={issue.resolutionNotes}
          />

          {/* Comments & Discussion */}
          <div className="bg-white dark:bg-slate-900 rounded-2xl border border-slate-200 dark:border-slate-800 p-6 shadow-sm space-y-6">
            <h3 className="text-base font-bold text-slate-900 dark:text-slate-100 flex items-center gap-2">
              <MessageSquare className="w-5 h-5 text-sky-600 dark:text-sky-400" />
              Comments & Municipal Updates ({issue.comments?.length || 0})
            </h3>

            {/* Comment Form */}
            {isAuthenticated ? (
              <form onSubmit={handleAddComment} className="space-y-3">
                <div className="relative">
                  <textarea
                    rows={3}
                    required
                    placeholder="Leave a comment or update for this issue..."
                    value={commentText}
                    onChange={(e) => setCommentText(e.target.value)}
                    className="w-full p-3 rounded-xl border border-slate-200 dark:border-slate-700 text-xs sm:text-sm focus:outline-none focus:ring-2 focus:ring-sky-500 bg-slate-50/50 dark:bg-slate-800 text-slate-900 dark:text-slate-100 placeholder-slate-400 dark:placeholder-slate-500"
                  />
                </div>

                <div className="flex flex-wrap items-center justify-between gap-2">
                  {(isStaff || isAdmin) && (
                    <label className="flex items-center gap-1.5 text-xs text-amber-800 dark:text-amber-300 bg-amber-50 dark:bg-amber-950/60 px-2.5 py-1 rounded-md border border-amber-200 dark:border-amber-800 cursor-pointer">
                      <Lock className="w-3 h-3 text-amber-600 dark:text-amber-400" />
                      <input
                        type="checkbox"
                        checked={isInternalNote}
                        onChange={(e) => setIsInternalNote(e.target.checked)}
                        className="rounded text-amber-600 focus:ring-amber-500"
                      />
                      <span className="font-semibold">Internal Staff Note (Hidden from Citizen)</span>
                    </label>
                  )}

                  <button
                    type="submit"
                    disabled={submittingComment || !commentText.trim()}
                    className="ml-auto inline-flex items-center gap-1.5 px-4 py-2 bg-sky-600 hover:bg-sky-700 text-white rounded-xl text-xs font-bold shadow-sm disabled:opacity-50 transition"
                  >
                    <Send className="w-3.5 h-3.5" />
                    Post Comment
                  </button>
                </div>
              </form>
            ) : (
              <div className="p-4 bg-slate-50 dark:bg-slate-800/60 rounded-xl text-center text-xs text-slate-500 dark:text-slate-400">
                Please{' '}
                <button onClick={() => navigate('/login')} className="text-sky-600 dark:text-sky-400 font-bold underline">
                  sign in
                </button>{' '}
                to leave a comment.
              </div>
            )}

            {/* Comments List */}
            <div className="divide-y divide-slate-100 dark:divide-slate-800">
              {issue.comments?.length === 0 ? (
                <p className="py-4 text-xs text-slate-400 italic">No comments yet.</p>
              ) : (
                issue.comments?.map((c) => (
                  <div key={c.id} className="py-3.5 space-y-1">
                    <div className="flex items-center justify-between text-xs">
                      <div className="flex items-center gap-2">
                        <span className="font-bold text-slate-800 dark:text-slate-200">{c.userFullName}</span>
                        <span className="text-[10px] font-semibold uppercase px-1.5 py-0.5 rounded bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300">
                          {c.userRole === 'ROLE_ADMIN' ? 'Admin' : c.userRole === 'ROLE_STAFF' ? 'Staff' : 'Citizen'}
                        </span>
                        {c.isInternalNote && (
                          <span className="text-[10px] font-bold text-amber-700 dark:text-amber-300 bg-amber-100 dark:bg-amber-950/70 px-1.5 py-0.5 rounded flex items-center gap-1">
                            <Lock className="w-2.5 h-2.5" /> Internal Note
                          </span>
                        )}
                      </div>
                      <span className="text-[10px] text-slate-400">
                        {new Date(c.createdAt).toLocaleDateString()} {new Date(c.createdAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
                      </span>
                    </div>
                    <p className="text-xs text-slate-700 dark:text-slate-300 leading-relaxed whitespace-pre-line">
                      {c.commentText}
                    </p>
                  </div>
                ))
              )}
            </div>
          </div>
        </div>

        {/* Sidebar: Map Pin & Status Timeline */}
        <div className="space-y-8">
          {/* Geolocation Card */}
          <div className="bg-white dark:bg-slate-900 rounded-2xl border border-slate-200 dark:border-slate-800 p-6 shadow-sm space-y-4">
            <h3 className="text-sm font-bold uppercase tracking-wider text-slate-700 dark:text-slate-200 flex items-center gap-2">
              <MapPin className="w-4 h-4 text-sky-600 dark:text-sky-400" />
              Incident Coordinates
            </h3>
            {issueMapCenter ? (
              <>
                <IssueMap
                  issues={[issue]}
                  center={issueMapCenter}
                  zoom={15}
                  height="250px"
                />
                <div className="flex items-center justify-between text-[11px] font-mono text-slate-500 dark:text-slate-400 bg-slate-50 dark:bg-slate-800 p-2.5 rounded-xl border border-slate-100 dark:border-slate-700">
                  <span>{Number(issue.latitude).toFixed(5)}, {Number(issue.longitude).toFixed(5)}</span>
                  <button
                    type="button"
                    onClick={() => navigate(`/?view=map&lat=${issue.latitude}&lng=${issue.longitude}`)}
                    className="font-sans font-semibold text-sky-600 dark:text-sky-400 hover:text-sky-800 dark:hover:text-sky-300 text-xs"
                  >
                    View on Bengaluru Map &rarr;
                  </button>
                </div>
              </>
            ) : (
              <div className="p-4 rounded-xl bg-slate-50 dark:bg-slate-800 text-xs text-slate-500 dark:text-slate-400 border border-slate-100 dark:border-slate-700">
                Coordinates unavailable for this report.
              </div>
            )}
          </div>

          {/* Audit Timeline */}
          <StatusTimeline timeline={issue.statusTimeline} />
        </div>
      </div>

      {/* Reopen Dispute Modal */}
      {showReopenModal && (
        <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="bg-white dark:bg-slate-900 rounded-2xl max-w-md w-full p-6 shadow-2xl border border-slate-200 dark:border-slate-800">
            <div className="flex items-center gap-3 mb-4">
              <div className="w-10 h-10 rounded-xl bg-rose-100 dark:bg-rose-950/60 text-rose-700 dark:text-rose-400 flex items-center justify-center shrink-0">
                <RotateCcw className="w-5 h-5" />
              </div>
              <div>
                <h3 className="text-base font-bold text-slate-900 dark:text-slate-100">Dispute & Reopen Issue</h3>
                <p className="text-xs text-slate-500 dark:text-slate-400">Explain why the resolution was incomplete</p>
              </div>
            </div>

            <form onSubmit={handleReopenSubmit} className="space-y-4">
              <div>
                <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                  Reason for Reopening *
                </label>
                <textarea
                  required
                  rows={3}
                  minLength={10}
                  placeholder="Explain why the issue has not been satisfactorily repaired..."
                  value={reopenReason}
                  onChange={(e) => setReopenReason(e.target.value)}
                  className="w-full p-2.5 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-slate-100 placeholder-slate-400 dark:placeholder-slate-500 text-xs focus:outline-none focus:ring-2 focus:ring-rose-500"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                  Attach New Photo Proof (Optional)
                </label>
                <input
                  type="file"
                  accept="image/*"
                  onChange={handleReopenImageUpload}
                  className="text-xs file:mr-3 file:py-1.5 file:px-3 file:rounded-lg file:border-0 file:text-xs file:font-semibold file:bg-slate-100 dark:file:bg-slate-800 file:text-slate-700 dark:file:text-slate-300 hover:file:bg-slate-200 dark:hover:file:bg-slate-700 text-slate-700 dark:text-slate-300"
                />
                {reopenUploading && <span className="text-[10px] text-sky-600 dark:text-sky-400 block mt-1">Uploading photo...</span>}
                {reopenImageKey && <span className="text-[10px] text-emerald-600 dark:text-emerald-400 font-semibold block mt-1">&check; Photo attached</span>}
              </div>

              <div className="flex items-center justify-end gap-2 pt-2 border-t border-slate-100 dark:border-slate-800">
                <button
                  type="button"
                  onClick={() => setShowReopenModal(false)}
                  className="px-3 py-1.5 text-xs font-medium text-slate-600 dark:text-slate-400 hover:text-slate-800 dark:hover:text-slate-200"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={verifying || !reopenReason.trim()}
                  className="px-4 py-2 bg-rose-600 hover:bg-rose-700 text-white text-xs font-bold rounded-xl transition"
                >
                  {verifying ? 'Submitting...' : 'Reopen Complaint'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Admin Assignment Modal */}
      {showAssignModal && !issue.assignedStaffId && !issue.assignedStaffName && (
        <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="bg-white dark:bg-slate-900 rounded-2xl max-w-md w-full p-6 shadow-2xl border border-slate-200 dark:border-slate-800 space-y-4">
            <div className="flex items-start justify-between gap-2 border-b border-slate-100 dark:border-slate-800 pb-3">
              <div>
                <h3 className="text-base font-bold text-slate-900 dark:text-slate-100 flex items-center gap-2">
                  <UserPlus className="w-5 h-5 text-indigo-600 dark:text-indigo-400" />
                  Route & Assign Ticket
                </h3>
                <span className="text-xs font-mono font-bold text-indigo-700 dark:text-indigo-300 bg-indigo-50 dark:bg-indigo-950/60 px-2 py-0.5 rounded-md mt-1 inline-block">
                  {issue.trackingNumber}
                </span>
              </div>
              <button
                type="button"
                onClick={() => setShowAssignModal(false)}
                className="text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 font-bold text-sm"
              >
                ✕
              </button>
            </div>

            <div className="p-3 bg-slate-50 dark:bg-slate-800/60 border border-slate-100 dark:border-slate-800 rounded-xl space-y-1">
              <h4 className="text-xs font-bold text-slate-800 dark:text-slate-200 line-clamp-1">{issue.title}</h4>
              <div className="flex flex-wrap items-center gap-x-2 text-[11px] text-slate-500 dark:text-slate-400">
                <span>Dept: <strong className="text-slate-700 dark:text-slate-300">{issue.departmentName || 'None'}</strong></span>
                <span>&bull;</span>
                <span>Status: <strong className="text-slate-700 dark:text-slate-300">Unassigned</strong></span>
              </div>
            </div>

            <form onSubmit={handleAssignSubmit} className="space-y-4">
              <div>
                <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                  Target Municipal Department *
                </label>
                <select
                  required
                  value={selectedDeptId}
                  onChange={handleDeptChange}
                  className="w-full px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 text-xs bg-white dark:bg-slate-800 text-slate-900 dark:text-slate-100 focus:ring-1 focus:ring-indigo-500"
                >
                  {departments.map((d) => (
                    <option key={d.id} value={d.id}>{d.name} ({d.code})</option>
                  ))}
                </select>
              </div>

              <div className="space-y-1.5">
                <div className="flex items-center justify-between">
                  <label className="text-xs font-semibold text-slate-700 dark:text-slate-300">
                    Assign to Field Staff (Optional)
                  </label>
                  <label className="flex items-center gap-1.5 cursor-pointer text-indigo-600 dark:text-indigo-400 hover:text-indigo-800 dark:hover:text-indigo-300 text-[11px] font-medium">
                    <input
                      type="checkbox"
                      checked={showAllStaff}
                      onChange={handleToggleShowAllStaff}
                      className="rounded border-slate-300 dark:border-slate-600 text-indigo-600 focus:ring-indigo-500 text-xs"
                    />
                    <span>Show all municipal staff</span>
                  </label>
                </div>

                <select
                  value={selectedStaffId}
                  onChange={(e) => setSelectedStaffId(e.target.value)}
                  className="w-full px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 text-xs bg-white dark:bg-slate-800 text-slate-900 dark:text-slate-100 focus:ring-1 focus:ring-indigo-500"
                >
                  <option value="">Leave in Department Queue (Unassigned)</option>
                  {deptStaffList.map((s) => (
                    <option key={s.id} value={s.id}>
                      {s.fullName} ({s.departmentName || s.role.replace('ROLE_', '')})
                    </option>
                  ))}
                </select>

                {!showAllStaff && deptStaffList.length === 0 && (
                  <p className="text-[11px] text-amber-600 dark:text-amber-400 bg-amber-50 dark:bg-amber-950/60 p-2 rounded-lg border border-amber-200 dark:border-amber-800">
                    ⚠️ No field staff currently registered in this department. Check <strong>Show all municipal staff</strong> above to assign across teams, or leave in Department Queue.
                  </p>
                )}
              </div>

              <div>
                <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
                  Internal Triage Notes
                </label>
                <input
                  type="text"
                  placeholder="e.g. High priority zone 4 dispatch, check water mains"
                  value={assignNotes}
                  onChange={(e) => setAssignNotes(e.target.value)}
                  className="w-full px-3 py-2 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-900 dark:text-slate-100 placeholder-slate-400 dark:placeholder-slate-500 text-xs focus:ring-1 focus:ring-indigo-500"
                />
              </div>

              <div className="flex items-center justify-end gap-2 pt-3 border-t border-slate-100 dark:border-slate-800">
                <button
                  type="button"
                  onClick={() => setShowAssignModal(false)}
                  className="px-3.5 py-1.5 text-xs text-slate-600 dark:text-slate-400 hover:text-slate-800 dark:hover:text-slate-200"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={assigning}
                  className="px-4 py-2 bg-indigo-600 hover:bg-indigo-700 text-white rounded-xl text-xs font-bold transition disabled:opacity-50"
                >
                  {assigning ? 'Routing...' : 'Confirm Assignment'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Staff Status Update Modal */}
      <StaffStatusModal
        issue={showStatusModal ? issue : null}
        onClose={() => setShowStatusModal(false)}
        onUpdated={(updated) => setIssue(updated)}
      />

      {/* Admin Hard Delete Modal */}
      <AdminDeleteIssueModal
        issue={showDeleteModal ? issue : null}
        onClose={(didDelete) => {
          setShowDeleteModal(false);
          if (didDelete) {
            if (returnTarget) {
              navigate(returnTarget, { replace: true });
            } else if (window.history.length > 1) {
              navigate(-1);
            } else {
              navigate('/', { replace: true });
            }
          }
        }}
      />
    </div>
  );
};

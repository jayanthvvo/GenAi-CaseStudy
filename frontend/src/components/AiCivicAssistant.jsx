import React, { useState, useRef, useEffect } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { useChat } from '../context/ChatContext';
import { agentApi } from '../api/agentApi';
import { mediaApi } from '../api/mediaApi';
import { chatApi } from '../api/chatApi';
import { findWaterBodyAtCoords, isPointInBengaluru } from './IssueMap';
import { ProtectedImage } from './ProtectedImage';
import { CopilotLauncher, CopilotPanel } from './CopilotShell';
import {
  AlertCircle,
  ArrowUpRight,
  Camera,
  CheckCircle2,
  MapPin,
  Paperclip,
  RefreshCw,
  ThumbsUp,
  X,
} from 'lucide-react';

const QUICK_ACTIONS = [
  { label: 'Report a pothole on the road', text: 'I want to report a pothole on the road' },
  { label: 'Report a streetlight outage', text: 'A streetlight is not working on our street' },
  { label: 'Report illegal garbage dumping', text: 'Illegal garbage dumping on the sidewalk' },
  { label: 'Report a water pipeline leak', text: 'Water pipeline burst and leaking clean water' },
  {
    label: 'Municipal resolution bylaws and SLAs',
    text: 'What are the official municipal resolution SLAs and penalty bylaws?',
  },
];

const BENGALURU_AREAS = [
  'Indiranagar',
  'Koramangala',
  'Whitefield',
  'HSR Layout',
  'Jayanagar',
  'Malleshwaram',
  'Hebbal',
  'Electronic City',
];

export function AiCivicAssistant() {
  const { user, isStaff, isAdmin, loading: authLoading } = useAuth();
  const {
    isChatOpen,
    setIsChatOpen,
    toggleChat,
    showHistory,
    toggleHistory,
    activeSessionId,
    sessionsList,
    startNewSession,
    selectSession,
    deleteSession,
    registerSessionActivity,
  } = useChat();

  const navigate = useNavigate();
  const location = useLocation();

  const getInitialWelcome = (currentUser) => {
    if (currentUser?.role === 'ROLE_STAFF') {
      return `Namaskara, Officer ${currentUser.fullName || 'Field Staff'}.\n\nAsk me to show your work orders, inspect the department queue, claim tickets, or update progress on-site.`;
    }
    if (currentUser?.role === 'ROLE_ADMIN') {
      return `Namaskara, ${currentUser.fullName || 'Administrator'}.\n\nQuery citywide metrics, inspect SLA breaches, review unassigned triage, or dispatch tickets.`;
    }
    if (currentUser) {
      return `Namaskara, ${currentUser.fullName || 'Citizen'}. How can I help you report or track municipal issues in Bengaluru today?`;
    }
    return 'Namaskara. I can help you report municipal issues across Bengaluru (BBMP, BESCOM, BWSSB) or answer policy queries.\n\nPlease sign in to report issues or ask civic queries.';
  };

  const getMessagesStorageKey = (sid) => `civic_chat_messages_${sid}`;

  const [inputMessage, setInputMessage] = useState('');
  const [loading, setLoading] = useState(false);
  const [activeAgent, setActiveAgent] = useState('ORCHESTRATOR');
  const [lastDraft, setLastDraft] = useState(null);
  const [nearbyDuplicates, setNearbyDuplicates] = useState([]);
  const [attachedFiles, setAttachedFiles] = useState([]);
  const [uploading, setUploading] = useState(false);
  const [uploadError, setUploadError] = useState(null);
  const [showLocationPicker, setShowLocationPicker] = useState(false);
  const [upvotedIds, setUpvotedIds] = useState(() => new Set());

  const [messages, setMessages] = useState(() => {
    if (activeSessionId) {
      const cached = localStorage.getItem(getMessagesStorageKey(activeSessionId));
      if (cached) {
        try {
          const parsed = JSON.parse(cached);
          if (Array.isArray(parsed) && parsed.length > 0) return parsed;
        } catch (e) {
          console.warn('Failed to parse cached chat messages:', e);
        }
      }
    }
    return [
      {
        sender: 'assistant',
        text: getInitialWelcome(user),
        activeAgent: 'ORCHESTRATOR',
        isWelcome: true,
      },
    ];
  });

  const messagesEndRef = useRef(null);
  const fileInputRef = useRef(null);
  const bottomFileInputRef = useRef(null);

  // Sync messages when activeSessionId changes
  useEffect(() => {
    setLastDraft(null);
    setNearbyDuplicates([]);
    setShowLocationPicker(false);
    setAttachedFiles([]);
    if (!activeSessionId) return;
    const cached = localStorage.getItem(getMessagesStorageKey(activeSessionId));
    if (cached) {
      try {
        const parsed = JSON.parse(cached);
        if (Array.isArray(parsed) && parsed.length > 0) {
          setMessages(parsed);
          return;
        }
      } catch (e) {
        console.warn('Failed to parse cached messages for session:', e);
      }
    }
    setMessages([
      {
        sender: 'assistant',
        text: getInitialWelcome(user),
        activeAgent: 'ORCHESTRATOR',
        isWelcome: true,
      },
    ]);
  }, [activeSessionId, user]);

  // Auto-persist messages to localStorage on every change
  useEffect(() => {
    if (activeSessionId && messages && messages.length > 0) {
      try {
        localStorage.setItem(getMessagesStorageKey(activeSessionId), JSON.stringify(messages));
      } catch (err) {
        console.warn('Failed to cache chat messages locally:', err);
      }
    }
  }, [activeSessionId, messages]);

  // Sync with Spring Boot MySQL backend on session initialization if needed (only for authenticated residents)
  useEffect(() => {
    const syncFromDb = async () => {
      if (authLoading || !user || isAdmin || isStaff || !activeSessionId) return;
      try {
        const dbMsgs = await chatApi.getSessionMessages(activeSessionId);
        if (dbMsgs && dbMsgs.length > 0) {
          setMessages((current) => {
            if (current.length <= 1) {
              return dbMsgs.map((m) => ({
                sender: m.sender ? m.sender.toLowerCase() : 'assistant',
                text: m.messageText,
                activeAgent: m.activeAgent || 'ORCHESTRATOR',
                toolsCalled: m.toolsCalled || [],
                tokenMetrics: m.tokensUsed ? { total_tokens: m.tokensUsed } : null,
              }));
            }
            return current;
          });
        }
      } catch (err) {
        console.debug('No remote chat messages to sync:', err);
      }
    };

    syncFromDb();
  }, [activeSessionId, authLoading, user, isAdmin, isStaff]);

  useEffect(() => {
    if (isChatOpen && !showHistory) {
      messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
    }
  }, [messages, isChatOpen, showHistory, loading]);

  const handleSendMessage = async (textToSend = inputMessage) => {
    const text = textToSend.trim();
    if (!text && attachedFiles.length === 0) return;

    const token = localStorage.getItem('accessToken');
    if (!token || !user) {
      navigate('/login');
      return;
    }

    const isAwaitingConfirmationNow =
      messages.length > 0 &&
      Boolean(messages[messages.length - 1]?.requiresConfirmation) &&
      !messages[messages.length - 1]?.isComplete;

    const isConfirming =
      /^(yes|confirm|proceed|submit|file\s*ticket)/i.test(text.toLowerCase()) ||
      text.toLowerCase().includes('submit this issue') ||
      text.toLowerCase().includes('confirm & submit') ||
      text.toLowerCase() === 'confirm';

    const hasPhotoAttached =
      attachedFiles.length > 0 ||
      Boolean(lastDraft?.attachmentKeys?.length || lastDraft?.attachment_keys?.length);

    // Mandatory Photo Evidence Guard for AI chatbot issue reporting
    if (isAwaitingConfirmationNow && isConfirming && !hasPhotoAttached) {
      setMessages((prev) => [
        ...prev,
        {
          sender: 'user',
          text,
        },
        {
          sender: 'assistant',
          text: '**Photographic Evidence Required**\n\nMunicipal guidelines require at least one photo before a complaint ticket can be dispatched to field crews. Please upload a photo in the review card above or attach one below before confirming.',
          activeAgent: 'CONFIRMATION_NODE',
          requiresConfirmation: true,
          draft: lastDraft,
        },
      ]);
      setInputMessage('');
      if (fileInputRef.current) fileInputRef.current.click();
      return;
    }

    const userMsg = {
      sender: 'user',
      text: text || 'Uploaded photo attachment',
      attachments: [...attachedFiles],
    };

    setMessages((prev) => [...prev, userMsg]);
    setInputMessage('');
    const existingDraftKeys = lastDraft?.attachmentKeys || lastDraft?.attachment_keys || [];
    const newKeys = attachedFiles.map((f) => f.fileKey || f.name).filter(Boolean);
    // Replace prior draft attachments when the user attaches/changes a photo; otherwise preserve existing draft keys.
    const currentAttachmentKeys = newKeys.length > 0 ? newKeys : existingDraftKeys;
    setAttachedFiles([]);
    setLoading(true);

    if (text) {
      registerSessionActivity(activeSessionId, text);
    }

    // Sliding window of the last 5 messages sent to LLM to prevent prompt bloat and minimize tokens
    const recentMessages = [...messages, userMsg].slice(-5).map((m) => ({
      role: m.sender === 'user' ? 'user' : 'assistant',
      content: m.text || '',
    }));

    try {
      const userPersona = user?.role === 'ROLE_ADMIN' ? 'ADMIN' : user?.role === 'ROLE_STAFF' ? 'STAFF' : 'RESIDENT';
      const response = await agentApi.chat({
        message: text || 'Attached photographic evidence',
        session_id: activeSessionId,
        auth_token: token,
        persona: userPersona,
        user_name: user?.fullName || null,
        user_email: user?.email || null,
        user_role: user?.role || null,
        attachment_keys: currentAttachmentKeys,
        recent_messages: recentMessages,
      });

      setActiveAgent(response.active_agent || 'ORCHESTRATOR');

      const rawCandidates = response.nearby_candidates || [];
      const activeUnresolvedDups = rawCandidates.filter(
        (c) => c.status !== 'RESOLVED' && c.status !== 'CLOSED' && c.status !== 'REJECTED'
      );

      let replyText = response.reply_text || response.replyText;
      const errMsg = response.error_message || response.errorMessage;
      let requiresConfirmation = Boolean(response.requires_confirmation ?? response.requiresConfirmation);
      const requiresPhoto = Boolean(response.requires_photo ?? response.requiresPhoto);
      let spatialBlocked = false;

      // Client-side defensive validation for Bengaluru BBMP boundaries & Water Body Geofences
      const draftLat = response.draft?.latitude;
      const draftLon = response.draft?.longitude;
      const deptCode = (response.draft?.departmentCode || response.draft?.department_code || '').toUpperCase();
      const catCode = (response.draft?.categoryCode || response.draft?.category_code || '').toUpperCase();
      const catName = (response.draft?.categoryName || response.draft?.category_name || '').toUpperCase();
      const isWaterIncompatible =
        deptCode.includes('ROAD') ||
        deptCode.includes('ELEC') ||
        catCode.includes('ROAD') ||
        catCode.includes('POTHOLE') ||
        catCode.includes('LIGHT') ||
        catCode.includes('ELEC') ||
        catName.includes('POTHOLE') ||
        catName.includes('ROAD') ||
        catName.includes('STREETLIGHT');

      if (draftLat != null && draftLon != null && !response.is_complete) {
        if (!isPointInBengaluru(draftLat, draftLon)) {
          replyText = `**Location Out of Municipal Jurisdiction**\n\nCoordinates \`(${Number(draftLat).toFixed(5)}, ${Number(draftLon).toFixed(5)})\` are outside Bengaluru BBMP limits.\n\nSelect **Change location** below or enter valid Bengaluru coordinates.`;
          requiresConfirmation = false;
          spatialBlocked = true;
        } else {
          const lake = findWaterBodyAtCoords(draftLat, draftLon);
          if (lake && isWaterIncompatible) {
            replyText = `**Water Body Geofence Restriction**\n\nCoordinates \`(${Number(draftLat).toFixed(5)}, ${Number(draftLon).toFixed(5)})\` fall directly inside **${lake.name}** (protected water body).\n\nLand-based complaints (potholes, footpaths, streetlights) cannot be filed inside a lake under NGT guidelines.\n- Select **Change location** below or enter road coordinates outside the lake.\n- Select **Discard** to cancel and report water or sanitation dumping instead.`;
            requiresConfirmation = false;
            spatialBlocked = true;
          }
        }
      }

      // If nearby candidate was already resolved, don't block reporting or ask to upvote resolved tickets
      if (!spatialBlocked && rawCandidates.length > 0 && activeUnresolvedDups.length === 0) {
        if (replyText?.includes('Proximity Duplicate Detected') || replyText?.includes('Upvote Existing Ticket')) {
          const dCatName = response.draft?.category_name || response.draft?.categoryName || 'Road Surface';
          const dAddr = response.draft?.address_text || response.draft?.addressText || 'Bengaluru';
          replyText = `A previous complaint near this location is already marked **RESOLVED / CLOSED**. Because that earlier work order was finished, you can file this report as a fresh active ticket.\n\n**Complaint Summary**\n\n- **Category**: ${dCatName}\n- **Priority**: \`${response.draft?.priority || 'MEDIUM'}\`\n- **Location**: ${dAddr}\n\nReply "Confirm" or select **Confirm & submit** below to file this issue with municipal dispatch.`;
          requiresConfirmation = true;
        }
      }

      if (response.is_complete) {
        setLastDraft(null);
        setNearbyDuplicates([]);
        setShowLocationPicker(false);
        setUploadError(null);
      } else {
        setLastDraft(response.draft || null);
        setNearbyDuplicates(spatialBlocked ? [] : activeUnresolvedDups);
      }

      const assistantMsg = {
        sender: 'assistant',
        text: replyText || errMsg || 'Unable to process request. Please check AI service logs.',
        isError: Boolean(errMsg),
        activeAgent: response.active_agent,
        draft: response.draft,
        nearbyCandidates: spatialBlocked ? [] : activeUnresolvedDups,
        trackingNumber: response.tracking_number,
        isComplete: response.is_complete,
        requiresConfirmation: requiresConfirmation,
        requiresPhoto: requiresPhoto,
        spatialBlocked: spatialBlocked,
        toolsCalled: response.tools_called || [],
        citations: response.citations || [],
        tokenMetrics: response.token_metrics || null,
      };

      setMessages((prev) => [...prev, assistantMsg]);
    } catch (err) {
      console.error('Agent chat error:', err);
      const errMsg = {
        sender: 'assistant',
        text: 'Unable to connect to the Civic Assistant backend. Please ensure the agent service is running on port 8000.',
        activeAgent: 'ORCHESTRATOR',
        isError: true,
      };
      setMessages((prev) => [...prev, errMsg]);
    } finally {
      setLoading(false);
    }
  };

  const handleFileUpload = async (e) => {
    const token = localStorage.getItem('accessToken');
    if (!token || !user) {
      navigate('/login');
      return;
    }

    const file = e.target.files?.[0];
    if (!file) return;

    const previewUrl = URL.createObjectURL(file);
    setUploading(true);
    setUploadError(null);
    try {
      const uploaded = await mediaApi.uploadFile(file);
      if (!uploaded?.fileKey) {
        throw new Error('Server did not return a valid file key.');
      }
      setAttachedFiles([
        {
          fileKey: uploaded.fileKey,
          fileUrl: uploaded.fileUrl || `/api/v1/media/download/${uploaded.fileKey}`,
          previewUrl,
          name: file.name,
          size: file.size,
        },
      ]);
    } catch (err) {
      URL.revokeObjectURL(previewUrl);
      const errDetail = err.response?.data?.message || err.message || 'Image upload failed. Please attach a valid JPG/PNG image under 10MB.';
      console.warn('Media upload failed:', errDetail);
      setUploadError(errDetail);
    } finally {
      setUploading(false);
      if (fileInputRef.current) fileInputRef.current.value = '';
      if (bottomFileInputRef.current) bottomFileInputRef.current.value = '';
    }
  };

  const handleDiscardDraft = async () => {
    setAttachedFiles([]);
    setUploadError(null);
    setLastDraft(null);
    setNearbyDuplicates([]);
    setShowLocationPicker(false);
    if (activeSessionId) {
      await agentApi.clearSession(activeSessionId);
    }
    setMessages((prev) => [
      ...prev,
      {
        sender: 'assistant',
        text: 'Draft discarded. Feel free to report a new civic issue or ask any Bengaluru municipal question.',
        activeAgent: 'CITIZEN_LANGGRAPH_REACT',
        isComplete: true,
      },
    ]);
  };

  const handleUpvoteCandidate = async (candidateId) => {
    const token = localStorage.getItem('accessToken');
    if (!token) {
      alert('Please log in as a resident to upvote this issue.');
      navigate('/login');
      return;
    }

    setLoading(true);
    try {
      await agentApi.upvoteCandidate(activeSessionId, candidateId, token);
      setUpvotedIds((prev) => new Set(prev).add(candidateId));
      setMessages((prev) => [
        ...prev,
        {
          sender: 'assistant',
          text: `Your upvote has been registered for ticket #${candidateId}. Municipal teams monitor ticket vote counts to prioritize crew dispatch.\n\nThis duplicate report is now closed. Let me know if you need anything else.`,
          activeAgent: 'ORCHESTRATOR',
          isComplete: true,
        },
      ]);
      setNearbyDuplicates([]);
      setLastDraft(null);
      setShowLocationPicker(false);
      setActiveAgent('ORCHESTRATOR');
    } catch (err) {
      console.error('Upvote error:', err);
      alert('Failed to register upvote. Please try again.');
    } finally {
      setLoading(false);
    }
  };

  const detectLocation = () => {
    const token = localStorage.getItem('accessToken');
    if (!token || !user) {
      navigate('/login');
      return;
    }

    if (!navigator.geolocation) {
      alert('Geolocation is not supported by your browser.');
      return;
    }

    navigator.geolocation.getCurrentPosition(
      (pos) => {
        const lat = pos.coords.latitude.toFixed(4);
        const lon = pos.coords.longitude.toFixed(4);
        setInputMessage((prev) => (prev ? `${prev} (Coordinates: ${lat}, ${lon})` : `My location is ${lat}, ${lon}`));
      },
      (err) => {
        alert('Could not retrieve current location: ' + err.message);
      }
    );
  };

  const isAwaitingConfirmation =
    messages.length > 0 &&
    Boolean(messages[messages.length - 1]?.requiresConfirmation) &&
    !messages[messages.length - 1]?.isComplete;

  const hasActiveDraft =
    Boolean(lastDraft && (lastDraft.categoryId || lastDraft.category_id)) ||
    isAwaitingConfirmation;

  // Strict Role Guard: Only render for authenticated Residents (hide on landing/auth pages and for Staff/Admin)
  if (
    !user ||
    location.pathname === '/login' ||
    location.pathname === '/register' ||
    isAdmin ||
    isStaff
  ) {
    return null;
  }

  return (
    <>
      {!isChatOpen && (
        <CopilotLauncher
          title="Civic Copilot"
          onClick={toggleChat}
          tooltip="Open Civic Copilot"
        />
      )}

      {isChatOpen && (
        <CopilotPanel
          ariaLabel="Civic Copilot Sidebar"
          title="Civic Copilot"
          emptyTitle={user ? `Hello, ${user.fullName || 'Citizen'}` : 'Civic Copilot'}
          emptySubtitle={
            user
              ? 'Report Bengaluru municipal issues, attach photo evidence, or ask about official SLAs and bylaws.'
              : 'Report potholes, dark streetlights, garbage dumps, or water leaks across Bengaluru.'
          }
          emptyNotice={
            !user ? (
              <div className="flex items-center justify-between gap-3 px-3 py-2 rounded-lg bg-zinc-50 dark:bg-white/[0.03] border border-zinc-200/80 dark:border-white/[0.08] text-[12px]">
                <span className="text-zinc-600 dark:text-zinc-400">
                  Sign in to file reports or ask civic queries.
                </span>
                <button
                  type="button"
                  onClick={() => navigate('/login')}
                  className="font-medium text-zinc-900 dark:text-zinc-100 hover:underline shrink-0 cursor-pointer"
                >
                  Sign in
                </button>
              </div>
            ) : null
          }
          showHistory={showHistory}
          onToggleHistory={toggleHistory}
          onNewChat={startNewSession}
          onClose={() => setIsChatOpen(false)}
          sessionsList={sessionsList}
          activeSessionId={activeSessionId}
          onSelectSession={selectSession}
          onDeleteSession={deleteSession}
          messages={messages}
          loading={loading}
          loadingText="Thinking..."
          messagesEndRef={messagesEndRef}
          renderAfterMessage={(m, idx) => (
            <>
              {/* Render attached files in user message */}
              {m.attachments && m.attachments.length > 0 && (
                <div className="mt-2 pt-2 border-t border-zinc-200/80 dark:border-white/[0.08] flex flex-wrap gap-1.5">
                  {m.attachments.map((att, i) => (
                    <span
                      key={i}
                      className="inline-flex items-center gap-1 text-[11px] bg-white/80 dark:bg-white/[0.06] text-zinc-700 dark:text-zinc-300 border border-zinc-200/80 dark:border-white/[0.08] px-2 py-0.5 rounded-md font-mono"
                    >
                      <Paperclip className="w-3 h-3 text-zinc-400" />
                      <span className="truncate max-w-[180px]">{att.name || att.fileKey}</span>
                    </span>
                  ))}
                </div>
              )}

              {/* Nearby Duplicate Card */}
              {m.nearbyCandidates && m.nearbyCandidates.length > 0 && (
                <div className="mt-3 p-3 bg-amber-500/[0.06] border border-amber-500/25 rounded-xl text-xs">
                  <div className="font-medium text-amber-800 dark:text-amber-300 flex items-center justify-between gap-2">
                    <span className="flex items-center gap-1.5">
                      <AlertCircle className="w-3.5 h-3.5 shrink-0" />
                      <span>Nearby duplicate found</span>
                    </span>
                    {m.nearbyCandidates[0].distanceMeters != null &&
                      Number.isFinite(Number(m.nearbyCandidates[0].distanceMeters)) && (
                        <span className="text-[11px] font-mono text-amber-700 dark:text-amber-400">
                          {Math.round(Number(m.nearbyCandidates[0].distanceMeters))}m away
                        </span>
                      )}
                  </div>
                  <p className="mt-1.5 text-zinc-800 dark:text-zinc-200 font-medium">
                    {m.nearbyCandidates[0].title}
                  </p>
                  <div className="mt-2.5">
                    <button
                      type="button"
                      disabled={loading || upvotedIds.has(m.nearbyCandidates[0].id)}
                      onClick={() => handleUpvoteCandidate(m.nearbyCandidates[0].id)}
                      className="bg-zinc-900 hover:bg-zinc-700 dark:bg-zinc-100 dark:hover:bg-white text-white dark:text-zinc-950 px-3 py-1.5 rounded-lg text-xs font-medium transition inline-flex items-center gap-1.5 cursor-pointer disabled:opacity-50"
                    >
                      <ThumbsUp className="w-3 h-3" />
                      <span>
                        {upvotedIds.has(m.nearbyCandidates[0].id) ? 'Upvoted' : 'Upvote existing ticket'}
                      </span>
                    </button>
                  </div>
                </div>
              )}

              {/* Spatial Restriction Action Controls (Lake / Boundary Guard) */}
              {m.spatialBlocked && idx === messages.length - 1 && !m.isComplete && (
                <div className="mt-3 pt-2.5 border-t border-zinc-200/70 dark:border-white/[0.07] flex items-center gap-2 flex-wrap">
                  <button
                    type="button"
                    onClick={() => setShowLocationPicker((prev) => !prev)}
                    className="bg-zinc-100 hover:bg-zinc-200 dark:bg-white/[0.06] dark:hover:bg-white/[0.1] text-zinc-800 dark:text-zinc-200 border border-zinc-200/80 dark:border-white/[0.08] py-1.5 px-3 rounded-lg text-xs transition font-medium inline-flex items-center gap-1.5 cursor-pointer"
                  >
                    <MapPin className="w-3.5 h-3.5 text-zinc-500 dark:text-zinc-400" />
                    <span>Change location</span>
                  </button>
                  <button
                    type="button"
                    onClick={handleDiscardDraft}
                    className="text-zinc-500 hover:text-rose-600 dark:text-zinc-400 dark:hover:text-rose-400 hover:bg-rose-500/10 py-1.5 px-2.5 rounded-lg text-xs transition font-medium cursor-pointer"
                  >
                    Discard
                  </button>
                </div>
              )}

              {/* Human-in-the-Loop Confirmation / Photo Evidence Card */}
              {(m.requiresConfirmation || m.requiresPhoto) && idx === messages.length - 1 && !m.isComplete && (() => {
                const existingKeys =
                  m.draft?.attachmentKeys ||
                  m.draft?.attachment_keys ||
                  lastDraft?.attachmentKeys ||
                  lastDraft?.attachment_keys ||
                  [];
                const hasPhoto =
                  attachedFiles.length > 0 ||
                  (Array.isArray(existingKeys) && existingKeys.length > 0);
                return (
                  <div className="mt-3 pt-3 border-t border-zinc-200/70 dark:border-white/[0.07] flex flex-col space-y-2.5">
                    {/* Priority selector */}
                    <div className="flex items-center gap-1.5 flex-wrap">
                      <span className="text-[11px] font-medium text-zinc-500 dark:text-zinc-400 mr-0.5">
                        Priority:
                      </span>
                      {[
                        { label: 'Low', val: 'low' },
                        { label: 'Medium', val: 'medium' },
                        { label: 'High', val: 'high' },
                        { label: 'Critical', val: 'critical' },
                      ].map((p) => (
                        <button
                          key={p.val}
                          type="button"
                          onClick={() => handleSendMessage(`Change priority to ${p.val}`)}
                          className="px-2 py-0.5 rounded-md text-[11px] font-medium bg-zinc-100 hover:bg-zinc-200 dark:bg-white/[0.05] dark:hover:bg-white/[0.1] border border-zinc-200/70 dark:border-white/[0.08] text-zinc-700 dark:text-zinc-300 transition-colors cursor-pointer"
                        >
                          {p.label}
                        </button>
                      ))}
                    </div>

                    {/* Mandatory Photo Proof Upload */}
                    <div
                      className={`p-2.5 rounded-xl border transition ${
                        !hasPhoto
                          ? 'bg-zinc-50 dark:bg-white/[0.02] border-zinc-200/80 dark:border-white/[0.08]'
                          : 'bg-emerald-500/[0.05] border-emerald-500/25'
                      }`}
                    >
                      <input
                        type="file"
                        ref={fileInputRef}
                        accept="image/*"
                        onChange={handleFileUpload}
                        className="hidden"
                      />

                      {!hasPhoto ? (
                        <div className="flex items-center justify-between gap-2.5">
                          <div className="min-w-0">
                            <div className="flex items-center gap-1.5">
                              <span className="text-xs font-medium text-zinc-900 dark:text-zinc-100">
                                Photo evidence
                              </span>
                              <span className="text-[10px] px-1.5 py-0.5 rounded bg-rose-500/10 text-rose-600 dark:text-rose-400 font-medium">
                                Required
                              </span>
                            </div>
                            <div className="text-[11px] text-zinc-500 dark:text-zinc-400 mt-0.5">
                              Required before dispatch to field teams
                            </div>
                            {uploadError && (
                              <div className="text-[11px] text-rose-600 dark:text-rose-400 mt-1">
                                {uploadError}
                              </div>
                            )}
                          </div>
                          <button
                            type="button"
                            onClick={() => fileInputRef.current?.click()}
                            disabled={uploading || loading}
                            className="px-2.5 py-1.5 text-xs font-medium rounded-lg bg-zinc-900 hover:bg-zinc-700 dark:bg-zinc-100 dark:hover:bg-white text-white dark:text-zinc-950 transition inline-flex items-center gap-1.5 cursor-pointer disabled:opacity-50 shrink-0"
                          >
                            {uploading ? (
                              <>
                                <RefreshCw className="w-3 h-3 animate-spin" />
                                <span>Uploading...</span>
                              </>
                            ) : (
                              <>
                                <Camera className="w-3.5 h-3.5" />
                                <span>Upload photo</span>
                              </>
                            )}
                          </button>
                        </div>
                      ) : (
                        <div className="flex items-center justify-between gap-2">
                          <div className="flex items-center gap-2.5 min-w-0">
                            {attachedFiles[0]?.previewUrl || attachedFiles[0]?.fileUrl ? (
                              <ProtectedImage
                                src={attachedFiles[0].previewUrl || attachedFiles[0].fileUrl}
                                alt="Evidence thumbnail"
                                className="w-9 h-9 rounded-lg object-cover border border-zinc-200 dark:border-white/[0.1] shrink-0 bg-zinc-100 dark:bg-zinc-800"
                              />
                            ) : (
                              <div className="w-9 h-9 rounded-lg bg-zinc-100 dark:bg-white/[0.06] border border-zinc-200 dark:border-white/[0.08] flex items-center justify-center shrink-0">
                                <Camera className="w-4 h-4 text-zinc-500 dark:text-zinc-400" />
                              </div>
                            )}
                            <div className="min-w-0">
                              <div className="flex items-center gap-1.5 text-xs font-medium text-zinc-900 dark:text-zinc-100 truncate">
                                <CheckCircle2 className="w-3.5 h-3.5 text-emerald-500 shrink-0" />
                                <span className="truncate">
                                  {attachedFiles[0]?.name || `${existingKeys.length} photo attached`}
                                </span>
                              </div>
                              <div className="text-[11px] text-emerald-600 dark:text-emerald-400">
                                Evidence attached
                              </div>
                            </div>
                          </div>
                          <div className="flex items-center gap-1 shrink-0">
                            <button
                              type="button"
                              onClick={() => fileInputRef.current?.click()}
                              disabled={uploading || loading}
                              className="text-[11px] font-medium text-zinc-600 dark:text-zinc-300 hover:text-zinc-900 dark:hover:text-white px-1.5 py-1 rounded hover:bg-zinc-100 dark:hover:bg-white/[0.06] cursor-pointer"
                            >
                              Change
                            </button>
                            {attachedFiles.length > 0 && (
                              <button
                                type="button"
                                onClick={() => setAttachedFiles([])}
                                className="text-zinc-400 hover:text-rose-500 p-1 rounded transition cursor-pointer"
                                title="Remove photo"
                                aria-label="Remove photo"
                              >
                                <X className="w-3.5 h-3.5" />
                              </button>
                            )}
                          </div>
                        </div>
                      )}
                    </div>

                    {/* Main action buttons */}
                    <div className="flex items-center gap-1.5 flex-wrap">
                      <button
                        type="button"
                        onClick={() => {
                          if (!hasPhoto) {
                            fileInputRef.current?.click();
                            return;
                          }
                          handleSendMessage('Yes, submit this issue now');
                        }}
                        className={`flex-1 min-w-[130px] font-medium py-1.5 px-3 rounded-lg text-xs transition inline-flex items-center justify-center gap-1.5 cursor-pointer ${
                          hasPhoto
                            ? 'bg-zinc-900 hover:bg-zinc-700 text-white dark:bg-zinc-100 dark:hover:bg-white dark:text-zinc-950'
                            : 'bg-zinc-100 dark:bg-white/[0.06] text-zinc-600 dark:text-zinc-300 hover:bg-zinc-200 dark:hover:bg-white/[0.1] border border-zinc-200/80 dark:border-white/[0.08]'
                        }`}
                        title={
                          !hasPhoto
                            ? 'Photo upload required before submitting'
                            : 'Confirm and submit to municipal dispatch'
                        }
                      >
                        <span>{hasPhoto ? 'Confirm & submit' : 'Upload photo to submit'}</span>
                      </button>
                      <button
                        type="button"
                        onClick={() => setShowLocationPicker((prev) => !prev)}
                        className="bg-zinc-100 hover:bg-zinc-200 dark:bg-white/[0.05] dark:hover:bg-white/[0.1] text-zinc-700 dark:text-zinc-300 border border-zinc-200/70 dark:border-white/[0.08] py-1.5 px-2.5 rounded-lg text-xs transition font-medium cursor-pointer"
                        title="Change Bengaluru location"
                      >
                        Location
                      </button>
                      <button
                        type="button"
                        onClick={() => handleSendMessage('No, I want to edit details')}
                        className="bg-zinc-100 hover:bg-zinc-200 dark:bg-white/[0.05] dark:hover:bg-white/[0.1] text-zinc-700 dark:text-zinc-300 border border-zinc-200/70 dark:border-white/[0.08] py-1.5 px-2.5 rounded-lg text-xs transition font-medium cursor-pointer"
                      >
                        Edit
                      </button>
                      <button
                        type="button"
                        onClick={handleDiscardDraft}
                        className="text-zinc-500 hover:text-rose-600 dark:text-zinc-400 dark:hover:text-rose-400 hover:bg-rose-500/10 py-1.5 px-2.5 rounded-lg text-xs transition font-medium cursor-pointer"
                        title="Discard current draft"
                      >
                        Discard
                      </button>
                    </div>
                  </div>
                );
              })()}

              {/* Quick Bengaluru Location Selection Chips */}
              {(showLocationPicker ||
                (m.sender === 'assistant' &&
                  (m.text.includes('Where in Bengaluru') ||
                    m.text.includes('specify an area') ||
                    m.text.includes('change location') ||
                    m.text.includes('set the new location')))) && (
                <div className="mt-3 p-3 bg-zinc-50 dark:bg-white/[0.03] border border-zinc-200/80 dark:border-white/[0.08] rounded-xl text-xs">
                  <div className="text-[11px] font-medium text-zinc-600 dark:text-zinc-300 mb-2 flex items-center justify-between">
                    <span className="flex items-center gap-1.5">
                      <MapPin className="w-3.5 h-3.5 text-zinc-400" />
                      <span>Select area</span>
                    </span>
                    <button
                      type="button"
                      onClick={() => {
                        setShowLocationPicker(false);
                        detectLocation();
                      }}
                      className="text-[11px] text-zinc-600 dark:text-zinc-300 hover:text-zinc-900 dark:hover:text-white hover:underline font-medium cursor-pointer"
                    >
                      Use GPS
                    </button>
                  </div>
                  <div className="flex flex-wrap gap-1.5">
                    {BENGALURU_AREAS.map((area) => (
                      <button
                        key={area}
                        type="button"
                        onClick={() => {
                          setShowLocationPicker(false);
                          handleSendMessage(`Change location to ${area}`);
                        }}
                        className="bg-white dark:bg-[#17181d] hover:bg-zinc-100 dark:hover:bg-white/[0.08] border border-zinc-200/80 dark:border-white/[0.08] text-zinc-700 dark:text-zinc-200 text-[11px] px-2.5 py-1 rounded-md font-medium transition cursor-pointer"
                      >
                        {area}
                      </button>
                    ))}
                  </div>
                </div>
              )}

              {/* Completed / Tracking Link Card */}
              {m.isComplete && m.trackingNumber && (
                <div className="mt-3 pt-2.5 border-t border-zinc-200/70 dark:border-white/[0.07] flex items-center justify-between gap-2">
                  <span className="text-[11px] font-mono font-medium text-zinc-700 dark:text-zinc-300 bg-zinc-100 dark:bg-white/[0.06] px-2 py-1 rounded-md border border-zinc-200/70 dark:border-white/[0.08]">
                    {m.trackingNumber}
                  </span>
                  <button
                    type="button"
                    onClick={() => {
                      setIsChatOpen(false);
                      navigate('/');
                    }}
                    className="inline-flex items-center gap-1 bg-zinc-900 hover:bg-zinc-700 dark:bg-zinc-100 dark:hover:bg-white text-white dark:text-zinc-950 px-2.5 py-1 rounded-lg text-xs font-medium transition cursor-pointer"
                  >
                    <span>View on map</span>
                    <ArrowUpRight className="w-3.5 h-3.5" />
                  </button>
                </div>
              )}

              {/* Municipal RAG Citations */}
              {m.sender === 'assistant' && m.citations && m.citations.length > 0 && (
                <div className="mt-2.5 pt-2 border-t border-zinc-200/60 dark:border-white/[0.06] flex flex-wrap gap-1.5 items-center">
                  <span className="text-[11px] text-zinc-400 dark:text-zinc-500">
                    Sources:
                  </span>
                  {Array.from(new Set(m.citations.map((c) => c.title || c.source)))
                    .slice(0, 4)
                    .map((title, cIdx) => (
                      <span
                        key={cIdx}
                        className="inline-flex items-center text-[11px] font-medium px-2 py-0.5 rounded-md bg-zinc-100 dark:bg-white/[0.05] text-zinc-600 dark:text-zinc-300 border border-zinc-200/70 dark:border-white/[0.07]"
                      >
                        {title}
                      </span>
                    ))}
                </div>
              )}
            </>
          )}
          quickActions={QUICK_ACTIONS}
          onQuickAction={(text) => handleSendMessage(text)}
          showQuickActions={!hasActiveDraft && !loading}
          composerTopSlot={
            attachedFiles.length > 0 || uploadError ? (
              <div className="px-3 pt-2.5 flex flex-col gap-1.5">
                {attachedFiles.length > 0 && (
                  <div className="inline-flex items-center gap-2 p-1.5 pr-2 rounded-lg bg-zinc-100 dark:bg-white/[0.06] border border-zinc-200/80 dark:border-white/[0.08] text-xs text-zinc-800 dark:text-zinc-200 max-w-full self-start">
                    {attachedFiles[0].previewUrl && (
                      <ProtectedImage
                        src={attachedFiles[0].previewUrl}
                        alt="Attachment preview"
                        className="w-5 h-5 rounded object-cover shrink-0"
                      />
                    )}
                    <span className="truncate font-medium text-[11.5px] max-w-[200px]">
                      {attachedFiles[0].name || 'Photo ready'}
                    </span>
                    <button
                      type="button"
                      onClick={() => setAttachedFiles([])}
                      className="text-zinc-400 hover:text-zinc-700 dark:hover:text-zinc-200 p-0.5 cursor-pointer"
                      title="Remove attachment"
                      aria-label="Remove attachment"
                    >
                      <X className="w-3 h-3" />
                    </button>
                  </div>
                )}
                {uploadError && (
                  <div className="text-[11px] text-rose-600 dark:text-rose-400 bg-rose-500/10 border border-rose-500/20 px-2.5 py-1.5 rounded-lg flex items-center justify-between gap-2">
                    <span className="truncate">{uploadError}</span>
                    <button
                      type="button"
                      onClick={() => setUploadError(null)}
                      className="text-rose-500 hover:text-rose-700 cursor-pointer shrink-0"
                      aria-label="Dismiss upload error"
                    >
                      <X className="w-3 h-3" />
                    </button>
                  </div>
                )}
              </div>
            ) : null
          }
          composerLeftActions={
            <>
              <button
                type="button"
                onClick={detectLocation}
                title="Use current GPS location"
                aria-label="Use current GPS location"
                className="w-7 h-7 rounded-lg text-zinc-500 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-100 hover:bg-zinc-100 dark:hover:bg-white/[0.07] transition-colors flex items-center justify-center cursor-pointer"
              >
                <MapPin className="w-4 h-4" strokeWidth={1.75} />
              </button>

              <input
                type="file"
                ref={bottomFileInputRef}
                accept="image/*"
                onChange={handleFileUpload}
                className="hidden"
              />
              <button
                type="button"
                onClick={() => bottomFileInputRef.current?.click()}
                title="Attach photo evidence"
                aria-label="Attach photo evidence"
                disabled={uploading || loading}
                className="w-7 h-7 rounded-lg text-zinc-500 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-100 hover:bg-zinc-100 dark:hover:bg-white/[0.07] transition-colors flex items-center justify-center cursor-pointer disabled:opacity-50"
              >
                {uploading ? (
                  <RefreshCw className="w-3.5 h-3.5 animate-spin" />
                ) : (
                  <Paperclip className="w-4 h-4" strokeWidth={1.75} />
                )}
              </button>
            </>
          }
          input={inputMessage}
          onInputChange={setInputMessage}
          onInputFocus={() => {
            if (!user || !localStorage.getItem('accessToken')) {
              navigate('/login');
            }
          }}
          onSubmit={(e) => {
            e.preventDefault();
            handleSendMessage();
          }}
          inputPlaceholder={
            hasActiveDraft
              ? 'Reply "Confirm" to submit, or edit details...'
              : user
              ? 'Ask anything, or describe a civic issue...'
              : 'Sign in to report civic issues...'
          }
          isSendDisabled={!inputMessage.trim() && attachedFiles.length === 0}
        />
      )}
    </>
  );
}

export default AiCivicAssistant;

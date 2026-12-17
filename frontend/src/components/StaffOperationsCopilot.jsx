import React, { useState, useRef, useEffect, useCallback } from 'react';
import { useLocation } from 'react-router-dom';
import { agentApi } from '../api/agentApi';
import { chatApi } from '../api/chatApi';
import { useAuth } from '../context/AuthContext';
import { CopilotLauncher, CopilotPanel } from './CopilotShell';

const createStaffWelcomeMessage = (fullName) => ({
  sender: 'assistant',
  text: `Namaskara, Officer ${fullName || 'Field Staff'}.\n\nI can help you monitor assigned work orders, claim tickets from your department queue, update repair statuses, and track SLA deadlines.`,
  toolsCalled: ['staff_welcome_guard'],
  isWelcome: true,
});

export const StaffOperationsCopilot = ({ onTicketUpdated }) => {
  const { user, isStaff, loading: authLoading } = useAuth();
  const location = useLocation();
  const [isOpen, setIsOpen] = useState(false);
  const [showHistory, setShowHistory] = useState(false);
  const [input, setInput] = useState('');
  const [loading, setLoading] = useState(false);
  const messagesEndRef = useRef(null);

  const getSessionsIndexKey = useCallback((u) => {
    return u?.id ? `staff_chat_sessions_u${u.id}` : 'staff_chat_sessions_guest';
  }, []);

  const getSessionStorageKey = useCallback((u) => {
    return u?.id ? `staff_chat_session_u${u.id}` : 'staff_chat_session_guest';
  }, []);

  const getMessagesStorageKey = (sid) => `staff_chat_messages_${sid}`;

  const belongsToStaff = useCallback((sid, u) => {
    if (!sid) return false;
    if (u?.id) return sid.startsWith(`staff-u${u.id}-`);
    return sid.startsWith('staff-guest-');
  }, []);

  // Initialize active sessionId
  const [sessionId, setSessionId] = useState(() => {
    const key = getSessionStorageKey(user);
    const existing = localStorage.getItem(key);
    if (existing && belongsToStaff(existing, user)) return existing;
    const newId = `staff-${user?.id ? `u${user.id}` : 'guest'}-${Date.now()}`;
    try {
      localStorage.setItem(key, newId);
    } catch {}
    return newId;
  });

  // Sessions list
  const [sessionsList, setSessionsList] = useState([]);

  // Messages state
  const [messages, setMessages] = useState(() => {
    if (sessionId) {
      const cached = localStorage.getItem(getMessagesStorageKey(sessionId));
      if (cached) {
        try {
          const parsed = JSON.parse(cached);
          if (Array.isArray(parsed) && parsed.length > 0) return parsed;
        } catch (e) {
          console.warn('Failed to parse cached staff messages:', e);
        }
      }
    }
    return [createStaffWelcomeMessage(user?.fullName)];
  });

  // Load and refresh sessions list from localStorage and MySQL
  const loadSessionsList = useCallback(async () => {
    const indexKey = getSessionsIndexKey(user);
    let localSessions = [];
    try {
      const cached = localStorage.getItem(indexKey);
      if (cached) {
        localSessions = JSON.parse(cached);
      }
    } catch (e) {
      console.warn('Failed to parse cached staff sessions index:', e);
    }

    localSessions = localSessions.filter((s) => belongsToStaff(s.id, user));

    if (sessionId && belongsToStaff(sessionId, user)) {
      const exists = localSessions.some((s) => s.id === sessionId);
      if (!exists) {
        const msgs = localStorage.getItem(getMessagesStorageKey(sessionId));
        let title = 'New Field Session';
        if (msgs) {
          try {
            const parsedMsgs = JSON.parse(msgs);
            const firstUserMsg = parsedMsgs.find((m) => m.sender === 'user');
            if (firstUserMsg?.text) {
              title = firstUserMsg.text.slice(0, 36) + (firstUserMsg.text.length > 36 ? '...' : '');
            }
          } catch {}
        }
        localSessions.unshift({
          id: sessionId,
          title,
          updatedAt: new Date().toISOString(),
        });
      }
    }

    setSessionsList(localSessions);

    // If authenticated as Staff and auth check completed, sync sessions from MySQL user messages
    if (!authLoading && isStaff && user?.email) {
      try {
        const dbMsgs = await chatApi.getUserMessages(user.email);
        if (dbMsgs && dbMsgs.length > 0) {
          const staffDbMsgs = dbMsgs.filter((m) => m.sessionId && m.sessionId.startsWith('staff-'));
          const groupedBySession = {};
          staffDbMsgs.forEach((m) => {
            if (!groupedBySession[m.sessionId]) {
              groupedBySession[m.sessionId] = [];
            }
            groupedBySession[m.sessionId].push(m);
          });

          let merged = [...localSessions];
          Object.entries(groupedBySession).forEach(([sid, sMsgs]) => {
            const existingIdx = merged.findIndex((s) => s.id === sid);
            const firstUserMsg = sMsgs.find((m) => m.sender === 'USER');
            const fallbackTitle = firstUserMsg?.messageText
              ? firstUserMsg.messageText.slice(0, 36) + (firstUserMsg.messageText.length > 36 ? '...' : '')
              : 'Field Operations Session';
            const latestMsg = sMsgs[sMsgs.length - 1];
            const updatedAt = latestMsg?.createdAt || new Date().toISOString();

            if (existingIdx >= 0) {
              if (!merged[existingIdx].title || merged[existingIdx].title === 'New Field Session') {
                merged[existingIdx].title = fallbackTitle;
              }
            } else {
              merged.push({
                id: sid,
                title: fallbackTitle,
                updatedAt,
              });
            }
          });

          merged.sort((a, b) => new Date(b.updatedAt || 0) - new Date(a.updatedAt || 0));
          setSessionsList(merged);
          try {
            localStorage.setItem(indexKey, JSON.stringify(merged));
          } catch {}
        }
      } catch (err) {
        console.debug('Failed to sync staff chat history from MySQL:', err);
      }
    }
  }, [user, isStaff, authLoading, sessionId, getSessionsIndexKey, belongsToStaff]);

  // Sync session on user changes
  useEffect(() => {
    const key = getSessionStorageKey(user);
    const existing = localStorage.getItem(key);
    let targetSessionId;
    if (existing && belongsToStaff(existing, user)) {
      targetSessionId = existing;
    } else {
      targetSessionId = `staff-${user?.id ? `u${user.id}` : 'guest'}-${Date.now()}`;
      try {
        localStorage.setItem(key, targetSessionId);
      } catch {}
    }
    setSessionId(targetSessionId);
    setShowHistory(false);
  }, [user?.id, getSessionStorageKey, belongsToStaff]);

  // Sync messages when sessionId changes (only for authenticated Staff)
  useEffect(() => {
    if (authLoading || !isStaff || !user || !sessionId) return;
    const cached = localStorage.getItem(getMessagesStorageKey(sessionId));
    if (cached) {
      try {
        const parsed = JSON.parse(cached);
        if (Array.isArray(parsed) && parsed.length > 0) {
          setMessages(parsed);
          return;
        }
      } catch (e) {
        console.warn('Failed to parse cached staff messages:', e);
      }
    }

    const fetchSessionFromDb = async () => {
      try {
        const dbMsgs = await chatApi.getSessionMessages(sessionId);
        if (dbMsgs && dbMsgs.length > 0) {
          const loaded = dbMsgs.map((m) => ({
            sender: m.sender ? m.sender.toLowerCase() : 'assistant',
            text: m.messageText,
            toolsCalled: Array.isArray(m.toolsCalled)
              ? m.toolsCalled
              : typeof m.toolsCalled === 'string' && m.toolsCalled.trim()
                ? m.toolsCalled.split(',').map((t) => t.trim()).filter(Boolean)
                : [],
            persona: 'STAFF',
          }));
          setMessages(loaded);
          try {
            localStorage.setItem(getMessagesStorageKey(sessionId), JSON.stringify(loaded));
          } catch {}
          return;
        }
      } catch (e) {
        console.debug('No remote staff session messages:', e);
      }
      setMessages([createStaffWelcomeMessage(user?.fullName)]);
    };

    fetchSessionFromDb();
  }, [sessionId, authLoading, isStaff, user]);

  // Refresh sessions list
  useEffect(() => {
    loadSessionsList();
  }, [sessionId, loadSessionsList]);

  // Auto-persist messages & update session index
  useEffect(() => {
    if (sessionId && messages && messages.length > 0) {
      try {
        localStorage.setItem(getMessagesStorageKey(sessionId), JSON.stringify(messages));
      } catch (err) {
        console.warn('Failed to cache staff messages:', err);
      }

      const firstUserMsg = messages.find((m) => m.sender === 'user');
      if (firstUserMsg?.text) {
        const newTitle = firstUserMsg.text.slice(0, 36) + (firstUserMsg.text.length > 36 ? '...' : '');
        setSessionsList((prev) => {
          const idx = prev.findIndex((s) => s.id === sessionId);
          let updated;
          if (idx >= 0) {
            updated = [...prev];
            updated[idx] = { ...updated[idx], title: newTitle, updatedAt: new Date().toISOString() };
          } else {
            updated = [{ id: sessionId, title: newTitle, updatedAt: new Date().toISOString() }, ...prev];
          }
          const indexKey = getSessionsIndexKey(user);
          try {
            localStorage.setItem(indexKey, JSON.stringify(updated));
          } catch {}
          return updated;
        });
      }
    }
  }, [sessionId, messages, user, getSessionsIndexKey]);

  const scrollToBottom = () => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  };

  useEffect(() => {
    if (isOpen && !showHistory) {
      scrollToBottom();
    }
  }, [messages, isOpen, showHistory]);

  const startNewSession = () => {
    const newId = `staff-${user?.id ? `u${user.id}` : 'guest'}-${Date.now()}`;
    const key = getSessionStorageKey(user);
    try {
      localStorage.setItem(key, newId);
    } catch {}
    setSessionId(newId);
    setMessages([createStaffWelcomeMessage(user?.fullName)]);
    setShowHistory(false);
  };

  const selectSession = (targetId) => {
    const key = getSessionStorageKey(user);
    try {
      localStorage.setItem(key, targetId);
    } catch {}
    setSessionId(targetId);
    setShowHistory(false);
  };

  const deleteSession = async (targetId) => {
    try {
      localStorage.removeItem(getMessagesStorageKey(targetId));
      await Promise.allSettled([
        chatApi.deleteSessionMessages(targetId),
        agentApi.clearSession(targetId),
      ]);
    } catch (e) {
      console.warn('Failed to delete staff session:', e);
    }

    const indexKey = getSessionsIndexKey(user);
    setSessionsList((prev) => {
      const filtered = prev.filter((s) => s.id !== targetId);
      try {
        localStorage.setItem(indexKey, JSON.stringify(filtered));
      } catch {}
      return filtered;
    });

    if (targetId === sessionId) {
      startNewSession();
    }
  };

  // Strict Role Guard: Only render for Staff members (not on auth pages)
  if (!isStaff || location.pathname === '/login' || location.pathname === '/register') {
    return null;
  }

  const handleSendMessage = async (textToSend) => {
    const query = (textToSend || input).trim();
    if (!query || loading) return;

    const token = localStorage.getItem('accessToken');
    if (!token) {
      alert('Authentication required. Please log in.');
      return;
    }

    setMessages((prev) => [...prev, { sender: 'user', text: query }]);
    if (!textToSend) setInput('');
    setLoading(true);

    try {
      const response = await agentApi.staffChat({
        message: query,
        session_id: sessionId,
        auth_token: token,
        user_name: user?.fullName || 'Field Technician',
        user_email: user?.email,
        user_role: user?.role || 'ROLE_STAFF',
      });

      const errMsg = response.error_message || response.errorMessage;
      const replyText = response.reply_text || response.replyText;

      setMessages((prev) => [
        ...prev,
        {
          sender: 'assistant',
          text: replyText || errMsg || 'Unable to process request. Please check AI service logs.',
          isError: Boolean(errMsg),
          toolsCalled: response.tools_called || response.toolsCalled || [],
          persona: response.persona || 'STAFF',
        },
      ]);

      // If an issue was claimed or updated, notify parent and dispatch event
      const tools = response.tools_called || response.toolsCalled || [];
      if (tools.some((t) => String(t).includes('claim_ticket') || String(t).includes('update_ticket_status'))) {
        if (onTicketUpdated) onTicketUpdated();
        window.dispatchEvent(new CustomEvent('cityreporter:ticket-updated'));
      }
    } catch (err) {
      console.error('Staff Copilot Error:', err);
      setMessages((prev) => [
        ...prev,
        {
          sender: 'assistant',
          text: 'Unable to connect to Field Operations Copilot. Please check backend service.',
          isError: true,
        },
      ]);
    } finally {
      setLoading(false);
    }
  };

  const quickActions = [
    { label: 'Show my assigned tasks', prompt: 'my tasks' },
    { label: 'Inspect department queue', prompt: 'department tasks' },
    { label: 'Check overdue SLA tickets', prompt: 'overdue' },
    { label: 'View copilot capabilities', prompt: '/capability' },
  ];

  return (
    <>
      {!isOpen && (
        <CopilotLauncher
          title="Field Copilot"
          onClick={() => setIsOpen(true)}
          tooltip="Open Field Copilot"
        />
      )}

      {isOpen && (
        <CopilotPanel
          ariaLabel="Field Copilot Sidebar"
          title="Field Copilot"
          emptyTitle={`Field Copilot`}
          emptySubtitle="Monitor assigned work orders, claim tickets from your department queue, update repair status, and track SLA deadlines."
          showHistory={showHistory}
          onToggleHistory={() => setShowHistory((prev) => !prev)}
          onNewChat={startNewSession}
          onClose={() => setIsOpen(false)}
          sessionsList={sessionsList}
          activeSessionId={sessionId}
          onSelectSession={selectSession}
          onDeleteSession={deleteSession}
          messages={messages}
          loading={loading}
          loadingText="Thinking..."
          messagesEndRef={messagesEndRef}
          renderAfterMessage={(m) => {
            const visibleTools = (m.toolsCalled || []).filter(
              (t) => t && !t.endsWith('_welcome_guard')
            );
            if (visibleTools.length === 0) return null;
            return (
              <div className="mt-2 pt-2 border-t border-zinc-200/60 dark:border-white/[0.06] flex flex-wrap gap-1">
                {visibleTools.map((t, i) => (
                  <span
                    key={i}
                    className="text-[10.5px] font-mono px-1.5 py-0.5 bg-zinc-100 dark:bg-white/[0.05] text-zinc-500 dark:text-zinc-400 rounded border border-zinc-200/60 dark:border-white/[0.06]"
                  >
                    {t}
                  </span>
                ))}
              </div>
            );
          }}
          quickActions={quickActions}
          onQuickAction={(prompt) => handleSendMessage(prompt)}
          showQuickActions={!loading}
          input={input}
          onInputChange={setInput}
          onSubmit={(e) => {
            e.preventDefault();
            handleSendMessage();
          }}
          inputPlaceholder="Ask about tasks, or claim a ticket..."
          isSendDisabled={!input.trim()}
        />
      )}
    </>
  );
};

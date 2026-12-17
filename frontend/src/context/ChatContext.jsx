import React, { createContext, useContext, useState, useEffect, useCallback } from 'react';
import { useAuth } from './AuthContext';
import { chatApi } from '../api/chatApi';
import { agentApi } from '../api/agentApi';

const ChatContext = createContext();

export const ChatProvider = ({ children }) => {
  const { user, isAuthenticated, loading: authLoading } = useAuth();

  // Sidebar visibility: open by default on larger desktop screens
  const [isChatOpen, setIsChatOpen] = useState(() => {
    const saved = localStorage.getItem('civic_chat_sidebar_open');
    if (saved !== null) {
      return saved === 'true';
    }
    return typeof window !== 'undefined' ? window.innerWidth >= 1024 : true;
  });

  // History panel toggle within the sidebar (like ChatGPT/Gemini history drawer)
  const [showHistory, setShowHistory] = useState(false);

  // Storage key for user session index
  const getSessionsIndexKey = useCallback((currentUser) => {
    return currentUser?.id ? `civic_chat_sessions_u${currentUser.id}` : 'civic_chat_sessions_guest';
  }, []);

  const getSessionStorageKey = useCallback((currentUser) => {
    return currentUser?.id ? `civic_chat_session_u${currentUser.id}` : 'civic_chat_session_guest';
  }, []);

  const getMessagesStorageKey = (sid) => `civic_chat_messages_${sid}`;

  const belongsToUser = useCallback((sid, currentUser) => {
    if (!sid) return false;
    if (currentUser?.id) {
      return sid.startsWith(`civic-u${currentUser.id}-`);
    }
    return sid.startsWith('civic-guest-');
  }, []);

  // Active session ID state
  const [activeSessionId, setActiveSessionId] = useState(() => {
    const key = getSessionStorageKey(user);
    const existing = localStorage.getItem(key);
    if (existing && belongsToUser(existing, user)) return existing;
    const newId = `civic-${user?.id ? `u${user.id}` : 'guest'}-${Date.now()}`;
    try {
      localStorage.setItem(key, newId);
    } catch {}
    return newId;
  });

  // Switch activeSessionId whenever logged-in user changes (login, logout, switch user)
  useEffect(() => {
    const key = getSessionStorageKey(user);
    const existing = localStorage.getItem(key);
    if (existing && belongsToUser(existing, user)) {
      setActiveSessionId(existing);
    } else {
      const newId = `civic-${user?.id ? `u${user.id}` : 'guest'}-${Date.now()}`;
      try {
        localStorage.setItem(key, newId);
      } catch {}
      setActiveSessionId(newId);
    }
    setShowHistory(false);
  }, [user?.id, getSessionStorageKey, belongsToUser]);

  // Sessions list
  const [sessionsList, setSessionsList] = useState([]);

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
      console.warn('Failed to parse cached session index:', e);
    }

    // Filter to ensure only sessions belonging to this user are present
    localSessions = localSessions.filter((s) => belongsToUser(s.id, user));

    // Also check current active session
    if (activeSessionId && belongsToUser(activeSessionId, user)) {
      const exists = localSessions.some((s) => s.id === activeSessionId);
      if (!exists) {
        // Check if there are messages for active session
        const msgs = localStorage.getItem(getMessagesStorageKey(activeSessionId));
        let title = 'New Conversation';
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
          id: activeSessionId,
          title,
          updatedAt: new Date().toISOString(),
        });
      }
    }

    setSessionsList(localSessions);

    // If authenticated and session verification completed, sync with MySQL user messages
    if (!authLoading && isAuthenticated && user?.email) {
      try {
        const dbMsgs = await chatApi.getUserMessages(user.email);
        if (dbMsgs && dbMsgs.length > 0) {
          // Group by sessionId
          const sessionMap = new Map();
          dbMsgs.forEach((msg) => {
            if (!sessionMap.has(msg.sessionId)) {
              sessionMap.set(msg.sessionId, {
                id: msg.sessionId,
                title: msg.sender === 'USER' ? msg.messageText.slice(0, 36) : 'Municipal Query',
                updatedAt: msg.createdAt,
                messageCount: 1,
              });
            } else {
              const item = sessionMap.get(msg.sessionId);
              item.messageCount = (item.messageCount || 1) + 1;
              if (item.title === 'Municipal Query' && msg.sender === 'USER') {
                item.title = msg.messageText.slice(0, 36);
              }
            }
          });

          const remoteSessions = Array.from(sessionMap.values());
          // Merge with local sessions
          const merged = [...localSessions];
          remoteSessions.forEach((rem) => {
            const found = merged.find((loc) => loc.id === rem.id);
            if (!found) {
              merged.push(rem);
            }
          });
          setSessionsList(merged);
          try {
            localStorage.setItem(indexKey, JSON.stringify(merged));
          } catch {}
        }
      } catch (err) {
        console.debug('Failed to sync remote sessions list:', err);
      }
    }
  }, [user, isAuthenticated, authLoading, activeSessionId, getSessionsIndexKey, belongsToUser]);

  useEffect(() => {
    loadSessionsList();
  }, [loadSessionsList]);

  // Persist sidebar state
  useEffect(() => {
    localStorage.setItem('civic_chat_sidebar_open', String(isChatOpen));
  }, [isChatOpen]);

  const toggleChat = useCallback(() => {
    setIsChatOpen((prev) => !prev);
  }, []);

  const openChat = useCallback(() => {
    setIsChatOpen(true);
  }, []);

  const closeChat = useCallback(() => {
    setIsChatOpen(false);
  }, []);

  const toggleHistory = useCallback(() => {
    setShowHistory((prev) => !prev);
  }, []);

  // Start a fresh new session
  const startNewSession = useCallback(() => {
    const key = getSessionStorageKey(user);
    const newId = `civic-${user?.id ? `u${user.id}` : 'guest'}-${Date.now()}`;
    try {
      localStorage.setItem(key, newId);
    } catch {}
    setActiveSessionId(newId);
    setShowHistory(false);
  }, [user, getSessionStorageKey]);

  // Switch to an existing session from history
  const selectSession = useCallback((sessionId) => {
    const key = getSessionStorageKey(user);
    try {
      localStorage.setItem(key, sessionId);
    } catch {}
    setActiveSessionId(sessionId);
    setShowHistory(false);
  }, [user, getSessionStorageKey]);

  // Delete a session from history & MySQL database
  const deleteSession = useCallback(async (sessionIdToDelete) => {
    const indexKey = getSessionsIndexKey(user);
    setSessionsList((prev) => {
      const updated = prev.filter((s) => s.id !== sessionIdToDelete);
      try {
        localStorage.setItem(indexKey, JSON.stringify(updated));
        localStorage.removeItem(getMessagesStorageKey(sessionIdToDelete));
      } catch {}
      return updated;
    });

    try {
      await Promise.all([
        chatApi.deleteSessionMessages(sessionIdToDelete),
        agentApi.clearSession(sessionIdToDelete),
      ]);
    } catch (err) {
      console.warn('Failed to delete session messages from MySQL backend:', err);
    }

    if (activeSessionId === sessionIdToDelete) {
      startNewSession();
    }
  }, [user, activeSessionId, getSessionsIndexKey, startNewSession]);

  // Update session title / metadata when a message is sent
  const registerSessionActivity = useCallback((sessionId, firstUserText) => {
    const indexKey = getSessionsIndexKey(user);
    setSessionsList((prev) => {
      let updated = [...prev];
      const existingIdx = updated.findIndex((s) => s.id === sessionId);
      const title = firstUserText
        ? firstUserText.slice(0, 36) + (firstUserText.length > 36 ? '...' : '')
        : 'Civic Conversation';

      if (existingIdx >= 0) {
        updated[existingIdx] = {
          ...updated[existingIdx],
          updatedAt: new Date().toISOString(),
          title: updated[existingIdx].title === 'New Conversation' ? title : updated[existingIdx].title,
        };
      } else {
        updated.unshift({
          id: sessionId,
          title,
          updatedAt: new Date().toISOString(),
        });
      }
      try {
        localStorage.setItem(indexKey, JSON.stringify(updated));
      } catch {}
      return updated;
    });
  }, [user, getSessionsIndexKey]);

  return (
    <ChatContext.Provider
      value={{
        isChatOpen,
        setIsChatOpen,
        toggleChat,
        openChat,
        closeChat,
        showHistory,
        setShowHistory,
        toggleHistory,
        activeSessionId,
        setActiveSessionId,
        sessionsList,
        startNewSession,
        selectSession,
        deleteSession,
        registerSessionActivity,
      }}
    >
      {children}
    </ChatContext.Provider>
  );
};

export const useChat = () => {
  const context = useContext(ChatContext);
  if (!context) {
    throw new Error('useChat must be used within a ChatProvider');
  }
  return context;
};

import React, { useEffect, useRef, useState, useCallback } from 'react';
import {
  ArrowUp,
  ArrowUpRight,
  ChevronLeft,
  History,
  Maximize2,
  Minimize2,
  PanelRightOpen,
  Plus,
  Trash2,
  X,
} from 'lucide-react';
import { MarkdownMessage, stripDecorativeSymbols } from './MarkdownMessage';

/**
 * Neutral monochrome tokens kept exported for backwards-compatibility across
 * copilot wrappers while keeping a unified Antigravity-style surface system.
 */
export const COPILOT_THEMES = {
  indigo: { accentText: 'text-zinc-700 dark:text-zinc-300' },
  violet: { accentText: 'text-zinc-700 dark:text-zinc-300' },
  amber: { accentText: 'text-zinc-700 dark:text-zinc-300' },
};

const DEFAULT_WIDTH = 400;
const EXPANDED_WIDTH = 540;
const MIN_WIDTH = 340;
const MAX_WIDTH = 640;

const formatRelativeTime = (isoString) => {
  if (!isoString) return '';
  const ts = new Date(isoString).getTime();
  if (Number.isNaN(ts)) return '';
  const diffSec = Math.max(0, Math.floor((Date.now() - ts) / 1000));
  if (diffSec < 60) return 'now';
  const diffMin = Math.floor(diffSec / 60);
  if (diffMin < 60) return `${diffMin}m`;
  const diffHr = Math.floor(diffMin / 60);
  if (diffHr < 24) return `${diffHr}h`;
  const diffDay = Math.floor(diffHr / 24);
  if (diffDay < 7) return `${diffDay}d`;
  return new Date(ts).toLocaleDateString([], { month: 'short', day: 'numeric' });
};

/**
 * Minimal bottom-right floating pill launcher shown when the right sidebar is collapsed.
 */
export function CopilotLauncher({
  title,
  onClick,
  tooltip,
}) {
  return (
    <div className="fixed bottom-5 right-5 z-30">
      <button
        type="button"
        onClick={onClick}
        title={tooltip || `Open ${title}`}
        className="inline-flex items-center gap-2 px-3.5 py-2 rounded-full bg-white/95 dark:bg-[#17181d]/95 backdrop-blur-md border border-zinc-200/90 dark:border-white/[0.1] text-zinc-900 dark:text-zinc-100 shadow-sm hover:bg-zinc-50 dark:hover:bg-[#1e2027] hover:border-zinc-300 dark:hover:border-white/[0.18] transition-colors cursor-pointer"
      >
        <PanelRightOpen className="w-3.5 h-3.5 text-zinc-500 dark:text-zinc-400 shrink-0" />
        <span className="text-[12.5px] font-medium tracking-tight whitespace-nowrap leading-none">
          {title}
        </span>
      </button>
    </div>
  );
}

/**
 * Minimal Antigravity-inspired right-hand AI sidebar with a subtle left-edge
 * resize handle, clean single-row icon header, flat conversation flow,
 * subtle shimmer thinking state, and unified bottom composer.
 */
export function CopilotPanel({
  ariaLabel,
  title,
  emptyTitle,
  emptySubtitle,
  emptyNotice = null,
  showHistory,
  onToggleHistory,
  onNewChat,
  onClose,
  sessionsList = [],
  activeSessionId,
  onSelectSession,
  onDeleteSession,
  messages = [],
  loading = false,
  loadingText = 'Thinking...',
  messagesEndRef,
  renderBeforeMessage,
  renderAfterMessage,
  quickActions = [],
  onQuickAction,
  showQuickActions = true,
  input,
  onInputChange,
  onInputFocus,
  onSubmit,
  inputPlaceholder = 'Ask anything...',
  composerTopSlot = null,
  composerLeftActions = null,
  isSendDisabled = false,
}) {
  const [panelWidth, setPanelWidth] = useState(() => {
    try {
      const saved = Number(localStorage.getItem('copilot_panel_width'));
      if (!Number.isNaN(saved) && saved >= MIN_WIDTH && saved <= MAX_WIDTH) {
        return saved;
      }
    } catch {}
    return DEFAULT_WIDTH;
  });
  const [isResizing, setIsResizing] = useState(false);
  const textareaRef = useRef(null);
  const resizeStartRef = useRef({ x: 0, width: DEFAULT_WIDTH });

  const isExpanded = panelWidth >= EXPANDED_WIDTH - 20;

  useEffect(() => {
    const el = textareaRef.current;
    if (!el) return;
    el.style.height = 'auto';
    el.style.height = `${Math.min(el.scrollHeight, 128)}px`;
  }, [input, showHistory]);

  const startResize = useCallback(
    (e) => {
      e.preventDefault();
      resizeStartRef.current = { x: e.clientX, width: panelWidth };
      setIsResizing(true);
    },
    [panelWidth]
  );

  useEffect(() => {
    if (!isResizing) return;

    const handleMouseMove = (e) => {
      const delta = resizeStartRef.current.x - e.clientX;
      const next = Math.min(
        MAX_WIDTH,
        Math.max(MIN_WIDTH, resizeStartRef.current.width + delta)
      );
      setPanelWidth(next);
    };

    const handleMouseUp = () => {
      setIsResizing(false);
    };

    window.addEventListener('mousemove', handleMouseMove);
    window.addEventListener('mouseup', handleMouseUp);
    return () => {
      window.removeEventListener('mousemove', handleMouseMove);
      window.removeEventListener('mouseup', handleMouseUp);
    };
  }, [isResizing]);

  useEffect(() => {
    if (!isResizing) {
      try {
        localStorage.setItem('copilot_panel_width', String(panelWidth));
      } catch {}
    }
  }, [panelWidth, isResizing]);

  const toggleExpand = () => {
    setPanelWidth(isExpanded ? DEFAULT_WIDTH : EXPANDED_WIDTH);
  };

  const handleKeyDown = (e) => {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      if (!isSendDisabled && !loading) {
        onSubmit(e);
      }
    }
  };

  const hasUserMessage = messages.some((m) => (m.role || m.sender) === 'user');
  const isInitialEmptyState =
    !showHistory &&
    !hasUserMessage &&
    !loading &&
    messages.length <= 1 &&
    !messages[0]?.isError &&
    !messages[0]?.requiresConfirmation &&
    !messages[0]?.isComplete;

  const activeSession = sessionsList.find((s) => s.id === activeSessionId);
  const rawSessionTitle = activeSession?.title
    ? stripDecorativeSymbols(activeSession.title)
    : '';
  const isDefaultSessionTitle =
    !rawSessionTitle ||
    rawSessionTitle === 'New Conversation' ||
    rawSessionTitle === 'New Field Session' ||
    rawSessionTitle === 'New Executive Briefing';
  const headerTitle =
    hasUserMessage && !isDefaultSessionTitle ? rawSessionTitle : title;

  return (
    <aside
      aria-label={ariaLabel}
      style={{ '--copilot-width': `${panelWidth}px` }}
      className={`relative w-full sm:w-[var(--copilot-width)] shrink-0 h-full flex flex-col border-l border-zinc-200/80 dark:border-white/[0.08] bg-white dark:bg-[#111215] overflow-hidden z-20 ${
        isResizing ? 'select-none' : 'transition-[width] duration-150 ease-out'
      }`}
    >
      {/* Left-edge drag resize handle */}
      <div
        role="separator"
        aria-orientation="vertical"
        aria-label="Resize assistant panel"
        onMouseDown={startResize}
        className="hidden sm:block absolute left-0 top-0 bottom-0 w-1 cursor-col-resize hover:bg-zinc-300/70 dark:hover:bg-white/[0.15] transition-colors z-30"
      />

      {/* Minimal single-row header */}
      <header className="h-11 px-3.5 border-b border-zinc-200/70 dark:border-white/[0.07] flex items-center justify-between gap-2 shrink-0">
        <div className="flex items-center gap-1.5 min-w-0">
          {showHistory ? (
            <button
              type="button"
              onClick={onToggleHistory}
              className="inline-flex items-center gap-1.5 text-[12.5px] font-medium text-zinc-900 dark:text-zinc-100 hover:text-zinc-600 dark:hover:text-zinc-300 transition-colors cursor-pointer"
            >
              <ChevronLeft className="w-3.5 h-3.5 text-zinc-500 dark:text-zinc-400" />
              <span>Past conversations</span>
            </button>
          ) : (
            <h2 className="text-[12.5px] font-medium text-zinc-900 dark:text-zinc-100 truncate">
              {headerTitle}
            </h2>
          )}
        </div>

        <div className="flex items-center gap-0.5 shrink-0">
          <button
            type="button"
            onClick={onNewChat}
            title="New conversation"
            aria-label="New conversation"
            className="w-7 h-7 rounded-md flex items-center justify-center text-zinc-500 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-100 hover:bg-zinc-100 dark:hover:bg-white/[0.07] transition-colors cursor-pointer"
          >
            <Plus className="w-4 h-4" strokeWidth={1.75} />
          </button>

          <button
            type="button"
            onClick={onToggleHistory}
            title="Conversation history"
            aria-label="Conversation history"
            aria-pressed={showHistory}
            className={`w-7 h-7 rounded-md flex items-center justify-center transition-colors cursor-pointer ${
              showHistory
                ? 'bg-zinc-100 dark:bg-white/[0.08] text-zinc-900 dark:text-zinc-100'
                : 'text-zinc-500 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-100 hover:bg-zinc-100 dark:hover:bg-white/[0.07]'
            }`}
          >
            <History className="w-3.5 h-3.5" strokeWidth={1.75} />
          </button>

          <button
            type="button"
            onClick={toggleExpand}
            title={isExpanded ? 'Default width' : 'Expand width'}
            aria-label={isExpanded ? 'Default width' : 'Expand width'}
            className="hidden lg:flex w-7 h-7 rounded-md items-center justify-center text-zinc-500 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-100 hover:bg-zinc-100 dark:hover:bg-white/[0.07] transition-colors cursor-pointer"
          >
            {isExpanded ? (
              <Minimize2 className="w-3.5 h-3.5" strokeWidth={1.75} />
            ) : (
              <Maximize2 className="w-3.5 h-3.5" strokeWidth={1.75} />
            )}
          </button>

          <button
            type="button"
            onClick={onClose}
            title="Close panel"
            aria-label="Close panel"
            className="w-7 h-7 rounded-md flex items-center justify-center text-zinc-500 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-100 hover:bg-zinc-100 dark:hover:bg-white/[0.07] transition-colors cursor-pointer"
          >
            <X className="w-4 h-4" strokeWidth={1.75} />
          </button>
        </div>
      </header>

      {/* Main Content Area */}
      {showHistory ? (
        <div className="flex-1 overflow-y-auto px-2.5 py-2.5">
          {sessionsList.length === 0 ? (
            <div className="flex flex-col items-center justify-center text-center py-16 px-4">
              <p className="text-xs font-medium text-zinc-500 dark:text-zinc-400">
                No past conversations
              </p>
            </div>
          ) : (
            <div className="space-y-0.5">
              {sessionsList.map((s) => {
                const isActive = s.id === activeSessionId;
                const cleanTitle =
                  stripDecorativeSymbols(s.title || '') ||
                  'Untitled conversation';
                return (
                  <div
                    key={s.id}
                    onClick={() => onSelectSession(s.id)}
                    className={`group flex items-center justify-between gap-2 px-2.5 py-2 rounded-lg transition-colors cursor-pointer ${
                      isActive
                        ? 'bg-zinc-100 dark:bg-white/[0.08] text-zinc-950 dark:text-zinc-50'
                        : 'text-zinc-700 dark:text-zinc-300 hover:bg-zinc-100/70 dark:hover:bg-white/[0.04]'
                    }`}
                  >
                    <p className="text-[12.5px] font-medium truncate flex-1 min-w-0">
                      {cleanTitle}
                    </p>

                    <div className="flex items-center shrink-0">
                      <span className="text-[11px] text-zinc-400 dark:text-zinc-500 group-hover:hidden">
                        {formatRelativeTime(s.updatedAt)}
                      </span>
                      <button
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          onDeleteSession(s.id, e);
                        }}
                        title="Delete conversation"
                        aria-label="Delete conversation"
                        className="hidden group-hover:inline-flex p-1 rounded text-zinc-400 hover:text-rose-500 dark:hover:text-rose-400 transition-colors cursor-pointer"
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>
      ) : (
        <>
          {/* Conversation Canvas */}
          {isInitialEmptyState ? (
            <div className="flex-1 overflow-y-auto px-5 py-8 flex flex-col justify-end">
              <div className="space-y-4">
                <div>
                  <h3 className="text-[15px] font-semibold tracking-tight text-zinc-900 dark:text-zinc-100">
                    {emptyTitle || title}
                  </h3>
                  {emptySubtitle && (
                    <p className="text-[12.5px] text-zinc-500 dark:text-zinc-400 mt-1.5 leading-relaxed">
                      {emptySubtitle}
                    </p>
                  )}
                </div>

                {emptyNotice}

                {showQuickActions && quickActions.length > 0 && (
                  <div className="space-y-1.5 pt-1">
                    {quickActions.map((qa, idx) => (
                      <button
                        key={idx}
                        type="button"
                        disabled={loading}
                        onClick={() =>
                          onQuickAction(qa.prompt ?? qa.query ?? qa.text)
                        }
                        className="group w-full flex items-center justify-between gap-3 px-3 py-2 rounded-lg text-left text-[12.5px] text-zinc-700 dark:text-zinc-300 bg-zinc-50/80 dark:bg-white/[0.03] hover:bg-zinc-100 dark:hover:bg-white/[0.06] border border-zinc-200/70 dark:border-white/[0.07] transition-colors cursor-pointer disabled:opacity-50"
                      >
                        <span className="truncate">{qa.label}</span>
                        <ArrowUpRight className="w-3.5 h-3.5 text-zinc-400 opacity-0 group-hover:opacity-100 transition-opacity shrink-0" />
                      </button>
                    ))}
                  </div>
                )}
              </div>
              <div ref={messagesEndRef} />
            </div>
          ) : (
            <div className="flex-1 overflow-y-auto px-4 py-4 space-y-5">
              {messages.map((msg, idx) => {
                if (
                  msg.isWelcome ||
                  (msg.toolsCalled || []).some((t) =>
                    t?.endsWith('_welcome_guard')
                  )
                ) {
                  return null;
                }
                const isUser = (msg.role || msg.sender) === 'user';
                if (isUser) {
                  return (
                    <div key={idx} className="w-full">
                      <div className="rounded-xl px-3.5 py-2.5 text-[13px] leading-relaxed bg-zinc-100/90 dark:bg-[#1b1c21] border border-zinc-200/60 dark:border-white/[0.06] text-zinc-900 dark:text-zinc-100">
                        <div className="whitespace-pre-wrap break-words">
                          {msg.text}
                        </div>
                        {renderAfterMessage && renderAfterMessage(msg, idx)}
                      </div>
                    </div>
                  );
                }

                return (
                  <div key={idx} className="w-full">
                    <div
                      className={
                        msg.isError
                          ? 'rounded-xl px-3.5 py-2.5 text-[12.5px] leading-relaxed bg-rose-500/[0.07] border border-rose-500/20 text-rose-700 dark:text-rose-300'
                          : 'px-0.5 text-[13px] leading-[1.6] text-zinc-800 dark:text-zinc-200'
                      }
                    >
                      {renderBeforeMessage && renderBeforeMessage(msg, idx)}
                      <MarkdownMessage content={msg.text} />
                      {renderAfterMessage && renderAfterMessage(msg, idx)}
                    </div>
                  </div>
                );
              })}

              {loading && (
                <div className="px-0.5 py-1">
                  <span className="copilot-shimmer text-[12.5px] font-medium">
                    {loadingText}
                  </span>
                </div>
              )}

              <div ref={messagesEndRef} />
            </div>
          )}

          {/* Unified Antigravity-style Bottom Composer */}
          <form onSubmit={onSubmit} className="px-3.5 pb-3.5 pt-2 shrink-0">
            <div className="rounded-2xl bg-white dark:bg-[#17181d] border border-zinc-200/90 dark:border-white/[0.09] focus-within:border-zinc-400 dark:focus-within:border-white/[0.22] transition-colors">
              {composerTopSlot}

              <textarea
                ref={textareaRef}
                rows={1}
                value={input}
                onChange={(e) => onInputChange(e.target.value)}
                onFocus={onInputFocus}
                onKeyDown={handleKeyDown}
                placeholder={inputPlaceholder}
                disabled={loading}
                className="w-full bg-transparent text-[13px] text-zinc-900 dark:text-zinc-100 placeholder:text-zinc-400 dark:placeholder:text-zinc-500 resize-none pt-3 pb-1 px-3.5 focus:outline-none max-h-32 leading-relaxed"
              />

              <div className="flex items-center justify-between gap-2 px-2.5 pb-2 pt-0.5">
                <div className="flex items-center gap-0.5 min-w-0">
                  {composerLeftActions}
                </div>

                <button
                  type="submit"
                  disabled={loading || isSendDisabled}
                  title="Send"
                  aria-label="Send message"
                  className={`w-7 h-7 rounded-full flex items-center justify-center shrink-0 transition-colors ${
                    loading || isSendDisabled
                      ? 'bg-zinc-100 text-zinc-400 dark:bg-white/[0.07] dark:text-zinc-600 cursor-not-allowed'
                      : 'bg-zinc-900 hover:bg-zinc-700 text-white dark:bg-zinc-100 dark:hover:bg-white dark:text-zinc-950 cursor-pointer'
                  }`}
                >
                  <ArrowUp className="w-3.5 h-3.5" strokeWidth={2.25} />
                </button>
              </div>
            </div>
          </form>
        </>
      )}
    </aside>
  );
}

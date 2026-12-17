import React, { createContext, useContext, useState } from 'react';
import ReactMarkdown from 'react-markdown';
import { ProtectedImage } from './ProtectedImage';

const ListContext = createContext({ depth: 0 });

const ChatMarkdownImage = ({ src, alt }) => {
  const [hidden, setHidden] = useState(false);
  if (!src || hidden) return null;

  if (src.includes('/api/v1/media/download/')) {
    return (
      <ProtectedImage
        src={src}
        alt={alt || 'Issue evidence'}
        fallback={null}
        loadingClassName="mt-1.5 mb-1 h-32 w-full max-w-[260px] rounded-lg animate-pulse bg-zinc-100 dark:bg-white/[0.06]"
        className="mt-1.5 mb-1 max-h-48 w-full max-w-[260px] object-cover rounded-lg border border-zinc-200/80 dark:border-white/[0.08]"
      />
    );
  }

  return (
    <img
      src={src}
      alt={alt || 'Issue evidence'}
      onError={() => setHidden(true)}
      className="mt-1.5 mb-1 max-h-48 w-full max-w-[260px] object-cover rounded-lg border border-zinc-200/80 dark:border-white/[0.08]"
    />
  );
};

/**
 * Strips decorative emojis / pictographic live symbols so AI responses render
 * with clean, minimal editorial typography regardless of upstream formatting.
 */
export const stripDecorativeSymbols = (text) => {
  if (typeof text !== 'string') return '';
  return text
    .replace(
      /(?:\p{Extended_Pictographic}|[\u2139\u2600-\u2712\u2714-\u27BF])[\uFE0F\u200D\u20E3]*[ \t]*/gu,
      ''
    )
    .replace(/^(#{1,6})([ \t]+)/gm, '$1 ')
    .replace(/(?<=\S)[ \t]{2,}/g, ' ')
    .replace(/[ \t]+(?=\n)/g, '')
    .trim();
};

/**
 * Normalizes plain Unicode bullet lines (`• ...`) into standard CommonMark
 * list syntax (`- ...`) so multi-line summaries render as structured lists
 * rather than collapsing onto a single line.
 */
const normalizeBullets = (text) => {
  if (typeof text !== 'string') return '';
  return text.replace(/(^|\n)([ \t]*)•[ \t]+/g, '$1$2- ');
};

export const MarkdownMessage = ({ content, className = '' }) => {
  if (!content) return null;

  const normalizedContent = normalizeBullets(stripDecorativeSymbols(content));

  return (
    <div className={`max-w-none text-inherit leading-relaxed ${className}`}>
      <ReactMarkdown
        components={{
          h1: ({ children }) => (
            <h3 className="font-semibold text-[13.5px] text-zinc-950 dark:text-zinc-50 mt-3 first:mt-0 mb-1.5 pb-1 border-b border-zinc-200/70 dark:border-white/[0.07]">
              {children}
            </h3>
          ),
          h2: ({ children }) => (
            <h4 className="font-semibold text-[13px] text-zinc-900 dark:text-zinc-100 mt-3 first:mt-0 mb-1">
              {children}
            </h4>
          ),
          h3: ({ children }) => (
            <h5 className="font-semibold text-[12.5px] text-zinc-900 dark:text-zinc-100 mt-3 first:mt-0 mb-1 leading-snug">
              {children}
            </h5>
          ),
          h4: ({ children }) => (
            <h6 className="font-medium text-[12.5px] text-zinc-800 dark:text-zinc-200 mt-2.5 first:mt-0 mb-1">
              {children}
            </h6>
          ),
          p: ({ children }) => (
            <p className="mb-2 last:mb-0 text-[13px] leading-[1.6] text-zinc-800 dark:text-zinc-200">
              {children}
            </p>
          ),
          ul: ({ children }) => {
            const { depth } = useContext(ListContext);
            const isNested = depth > 0;
            return (
              <ListContext.Provider value={{ depth: depth + 1 }}>
                <ul
                  className={
                    isNested
                      ? 'mt-1 mb-1 space-y-1 pl-3.5 ml-1 border-l border-zinc-200 dark:border-white/[0.1] list-none'
                      : 'my-1.5 space-y-1 pl-0 list-none'
                  }
                >
                  {children}
                </ul>
              </ListContext.Provider>
            );
          },
          ol: ({ children }) => {
            const { depth } = useContext(ListContext);
            return (
              <ListContext.Provider value={{ depth: depth + 1 }}>
                <ol className="list-decimal pl-5 my-1.5 space-y-1 text-[13px] leading-[1.6] text-zinc-800 dark:text-zinc-200">
                  {children}
                </ol>
              </ListContext.Provider>
            );
          },
          li: ({ children }) => {
            const { depth } = useContext(ListContext);
            const isSubItem = depth > 1;

            return (
              <li
                className={`flex items-start text-[13px] leading-[1.6] [&>p]:mb-0 ${
                  isSubItem
                    ? 'text-zinc-600 dark:text-zinc-400'
                    : 'text-zinc-800 dark:text-zinc-200'
                }`}
              >
                {isSubItem ? (
                  <span className="text-zinc-400 dark:text-zinc-500 mr-2 shrink-0 select-none text-[12px] leading-[1.6]">
                    -
                  </span>
                ) : (
                  <span className="inline-block w-1 h-1 rounded-full bg-zinc-400 dark:bg-zinc-500 mt-[9px] mr-2.5 shrink-0" />
                )}
                <span className="flex-1 min-w-0 [&>p]:mb-0">{children}</span>
              </li>
            );
          },
          strong: ({ children }) => (
            <strong className="font-semibold text-zinc-950 dark:text-zinc-50">
              {children}
            </strong>
          ),
          em: ({ children }) => (
            <em className="italic text-zinc-600 dark:text-zinc-400">
              {children}
            </em>
          ),
          hr: () => (
            <hr className="my-3 border-zinc-200/70 dark:border-white/[0.07]" />
          ),
          code: ({ children }) => (
            <code className="px-1.5 py-0.5 rounded text-[11.5px] font-mono bg-zinc-100 dark:bg-white/[0.07] text-zinc-800 dark:text-zinc-200 border border-zinc-200/70 dark:border-white/[0.07]">
              {children}
            </code>
          ),
          blockquote: ({ children }) => (
            <blockquote className="border-l-2 border-zinc-300 dark:border-white/20 pl-3 my-2 text-[12.5px] text-zinc-600 dark:text-zinc-400">
              {children}
            </blockquote>
          ),
          img: ({ src, alt }) => <ChatMarkdownImage src={src} alt={alt} />,
        }}
      >
        {normalizedContent}
      </ReactMarkdown>
    </div>
  );
};

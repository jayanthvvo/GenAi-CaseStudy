import React, { useEffect, useState } from 'react';
import { Image as ImageIcon } from 'lucide-react';
import { apiClient } from '../api/client';

/**
 * Renders images served behind authenticated /api/v1/media/download/** endpoints by fetching
 * the blob with Authorization Bearer headers (and seamless token refresh via apiClient).
 */
export const ProtectedImage = ({
  src,
  alt,
  className = '',
  fallback = undefined,
  loadingClassName = 'w-full h-full animate-pulse bg-zinc-100 dark:bg-zinc-900',
}) => {
  const [resolvedUrl, setResolvedUrl] = useState(null);
  const [failed, setFailed] = useState(false);

  const mediaMarker = '/api/v1/media/download/';
  const mediaIdx = typeof src === 'string' ? src.indexOf(mediaMarker) : -1;
  const needsAuthFetch = mediaIdx >= 0;

  useEffect(() => {
    let active = true;
    let objectUrl = null;
    setFailed(false);

    if (!src) {
      setResolvedUrl(null);
      return () => {};
    }

    if (!needsAuthFetch) {
      setResolvedUrl(src);
      return () => {};
    }

    const requestPath = `/media/download/${src.slice(mediaIdx + mediaMarker.length)}`;

    apiClient
      .get(requestPath, { responseType: 'blob' })
      .then((res) => {
        if (!active) return;
        objectUrl = URL.createObjectURL(res.data);
        setResolvedUrl(objectUrl);
      })
      .catch(() => {
        if (active) setFailed(true);
      });

    return () => {
      active = false;
      if (objectUrl) {
        URL.revokeObjectURL(objectUrl);
      }
    };
  }, [src, needsAuthFetch, mediaIdx]);

  if (failed || !src) {
    if (fallback !== undefined) {
      return fallback;
    }
    return (
      <div className="w-full h-full flex items-center justify-center bg-zinc-100 dark:bg-black/30 text-zinc-400">
        <ImageIcon className="w-5 h-5 opacity-40" />
      </div>
    );
  }

  if (!resolvedUrl) {
    return <span className={`block ${loadingClassName}`} />;
  }

  return (
    <img
      src={resolvedUrl}
      alt={alt || 'Uploaded evidence'}
      className={className}
      onError={() => setFailed(true)}
    />
  );
};

export default ProtectedImage;

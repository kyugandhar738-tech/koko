import { useCallback, useEffect, useRef, useState } from 'react';
import { api, ApiError } from '../api/client';
import type { PublicMenu } from '../types';

export function useLiveMenu(slug: string | undefined) {
  const [menu, setMenu] = useState<PublicMenu | null>(null);
  const [loading, setLoading] = useState(true);
  const [notFound, setNotFound] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [liveStatus, setLiveStatus] = useState<'connecting' | 'live' | 'reconnecting'>('connecting');

  const hasHadErrorRef = useRef(false);
  const nextResetAtRef = useRef<number | null>(null);

  const fetchMenu = useCallback(async () => {
    if (!slug) return;
    try {
      const data = await api.getPublicMenu(slug);
      setMenu(data);
      setNotFound(false);
      setError(null);
      nextResetAtRef.current = new Date(data.nextResetAt).getTime();
    } catch (err) {
      if (err instanceof ApiError && err.status === 404) {
        setNotFound(true);
        setMenu(null);
      } else {
        setError(err instanceof ApiError ? err.message : 'Unable to load menu');
      }
    } finally {
      setLoading(false);
    }
  }, [slug]);

  // Initial fetch
  useEffect(() => {
    setLoading(true);
    setNotFound(false);
    fetchMenu();
  }, [fetchMenu]);

  // SSE subscription with reconnect full refetch
  useEffect(() => {
    if (!slug || notFound) return;

    let closed = false;
    let source: EventSource | null = null;
    let retryTimer: number | null = null;
    let retryDelay = 1500;

    const connect = () => {
      if (closed) return;
      source = new EventSource(`/api/public/menus/${encodeURIComponent(slug)}/events`);

      source.addEventListener('connected', () => {
        setLiveStatus('live');
        retryDelay = 1500;
        if (hasHadErrorRef.current) {
          hasHadErrorRef.current = false;
          fetchMenu();
        }
      });

      source.addEventListener('menu-updated', () => {
        fetchMenu();
      });

      source.onerror = () => {
        hasHadErrorRef.current = true;
        setLiveStatus('reconnecting');
        if (source && source.readyState === EventSource.CLOSED) {
          source.close();
          retryTimer = window.setTimeout(() => {
            retryDelay = Math.min(retryDelay * 2, 15000);
            connect();
          }, retryDelay);
        }
      };
    };

    connect();

    return () => {
      closed = true;
      if (retryTimer !== null) window.clearTimeout(retryTimer);
      source?.close();
    };
  }, [slug, notFound, fetchMenu]);

  // Auto-refresh across day reset / midnight boundary
  useEffect(() => {
    if (!menu?.nextResetAt) return;
    const resetMs = new Date(menu.nextResetAt).getTime();
    const delay = Math.max(1000, resetMs - Date.now() + 1000);
    // Cap timeout to 24h to stay well within 32-bit timer limits
    const boundedDelay = Math.min(delay, 24 * 60 * 60 * 1000);

    const timer = window.setTimeout(() => {
      fetchMenu();
    }, boundedDelay);

    return () => window.clearTimeout(timer);
  }, [menu?.nextResetAt, fetchMenu]);

  // Refetch if tab wakes up after reset time
  useEffect(() => {
    const onVisibilityChange = () => {
      if (document.visibilityState === 'visible') {
        const resetMs = nextResetAtRef.current;
        if (resetMs !== null && Date.now() >= resetMs) {
          fetchMenu();
        }
      }
    };
    document.addEventListener('visibilitychange', onVisibilityChange);
    return () => document.removeEventListener('visibilitychange', onVisibilityChange);
  }, [fetchMenu]);

  return { menu, loading, notFound, error, liveStatus, refresh: fetchMenu };
}

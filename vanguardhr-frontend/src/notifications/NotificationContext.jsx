import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { fetchEventSource } from '@microsoft/fetch-event-source';
import { API_BASE_URL } from '../api/client';
import { useAuth } from '../auth/AuthContext';

const NotificationContext = createContext(null);

const TOAST_LIFETIME_MS = 7000;
const MAX_TOASTS = 4;
const RETRY_MS = 3000;

class StopStreaming extends Error {}

let nextToastId = 1;

export function NotificationProvider({ children }) {
  const { token } = useAuth();
  const [toasts, setToasts] = useState([]);
  const [eventVersion, setEventVersion] = useState(0);

  const dismiss = useCallback((id) => {
    setToasts((prev) => prev.filter((toast) => toast.id !== id));
  }, []);

  useEffect(() => {
    if (!token) return undefined;
    const controller = new AbortController();

    fetchEventSource(`${API_BASE_URL}/notifications/stream`, {
      headers: { Authorization: `Bearer ${token}` },
      signal: controller.signal,
      openWhenHidden: true,
      async onopen(response) {
        if (response.ok) return;
        if (response.status === 401 || response.status === 403) throw new StopStreaming();
        throw new Error(`Notification stream failed with status ${response.status}`);
      },
      onmessage(message) {
        if (message.event !== 'notification') return;
        let event;
        try {
          event = JSON.parse(message.data);
        } catch {
          return;
        }
        const id = nextToastId++;
        setToasts((prev) => [...prev, { id, level: event.level, message: event.message }].slice(-MAX_TOASTS));
        setEventVersion((v) => v + 1);
        setTimeout(() => dismiss(id), TOAST_LIFETIME_MS);
      },
      onclose() {
        // The server ends each stream after a while. Throwing makes the library reconnect.
        throw new Error('Notification stream closed');
      },
      onerror(error) {
        if (error instanceof StopStreaming) throw error;
        return RETRY_MS;
      },
    }).catch(() => {
      // Streaming stopped for good, for example because the login expired.
    });

    return () => controller.abort();
  }, [token, dismiss]);

  const value = useMemo(() => ({ toasts, dismiss, eventVersion }), [toasts, dismiss, eventVersion]);

  return <NotificationContext.Provider value={value}>{children}</NotificationContext.Provider>;
}

export function useNotifications() {
  return useContext(NotificationContext);
}

// Changes every time a notification arrives. Put it in an effect's dependencies to reload data.
export function useEventVersion() {
  return useContext(NotificationContext)?.eventVersion ?? 0;
}
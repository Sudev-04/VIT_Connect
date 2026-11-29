import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import { Client } from '@stomp/stompjs';

import { api, WS_URL } from './api';
import { useAuth } from './auth';

const RealtimeContext = createContext(null);

/**
 * One WebSocket (STOMP) connection for the whole app while logged in.
 * - New chat messages arrive on /user/queue/messages and are passed to every screen listening.
 * - Notifications arrive on /user/queue/notifications and bump the unread badge.
 * - If the connection drops (Wi-Fi change, server restart), it reconnects automatically.
 */
export function RealtimeProvider({ children }) {
  const { token } = useAuth();
  const clientRef = useRef(null);
  const messageListeners = useRef(new Set());
  const notificationListeners = useRef(new Set());
  const [connected, setConnected] = useState(false);
  const [unreadNotifications, setUnreadNotifications] = useState(0);

  const refreshUnread = useCallback(async () => {
    try {
      const res = await api('/api/notifications/unread-count');
      setUnreadNotifications(res.count);
    } catch {
      // badge is best-effort
    }
  }, []);

  useEffect(() => {
    if (!token) return undefined;
    refreshUnread();

    const client = new Client({
      brokerURL: WS_URL,
      connectHeaders: { Authorization: `Bearer ${token}` },
      reconnectDelay: 3000,
      // React Native's WebSocket needs these two settings for STOMP to parse frames correctly.
      forceBinaryWSFrames: true,
      appendMissingNULLonIncoming: true,
      onConnect: () => {
        setConnected(true);
        client.subscribe('/user/queue/messages', (frame) => {
          const message = JSON.parse(frame.body);
          messageListeners.current.forEach((listener) => listener(message));
        });
        client.subscribe('/user/queue/notifications', (frame) => {
          const notification = JSON.parse(frame.body);
          setUnreadNotifications((n) => n + 1);
          notificationListeners.current.forEach((listener) => listener(notification));
        });
      },
      onWebSocketClose: () => setConnected(false),
      onStompError: () => setConnected(false),
    });
    client.activate();
    clientRef.current = client;
    return () => {
      client.deactivate();
      clientRef.current = null;
      setConnected(false);
    };
  }, [token, refreshUnread]);

  /** Sends over the WebSocket when connected, otherwise falls back to a normal HTTP request. */
  const sendMessage = useCallback(async (conversationId, content) => {
    const client = clientRef.current;
    if (client?.connected) {
      client.publish({ destination: '/app/chat.send', body: JSON.stringify({ conversationId, content }) });
      return null;
    }
    return api(`/api/conversations/${conversationId}/messages`, { method: 'POST', body: { content } });
  }, []);

  const value = useMemo(() => ({
    connected,
    sendMessage,
    unreadNotifications,
    setUnreadNotifications,
    refreshUnread,
    onMessage: (listener) => {
      messageListeners.current.add(listener);
      return () => messageListeners.current.delete(listener);
    },
    onNotification: (listener) => {
      notificationListeners.current.add(listener);
      return () => notificationListeners.current.delete(listener);
    },
  }), [connected, sendMessage, unreadNotifications, refreshUnread]);

  return <RealtimeContext.Provider value={value}>{children}</RealtimeContext.Provider>;
}

export function useRealtime() {
  return useContext(RealtimeContext);
}

/** Runs `handler` for every live chat message while the calling screen is mounted. */
export function useMessageListener(handler) {
  const { onMessage } = useRealtime();
  const ref = useRef(handler);
  ref.current = handler;
  useEffect(() => onMessage((m) => ref.current(m)), [onMessage]);
}

export function useNotificationListener(handler) {
  const { onNotification } = useRealtime();
  const ref = useRef(handler);
  ref.current = handler;
  useEffect(() => onNotification((n) => ref.current(n)), [onNotification]);
}

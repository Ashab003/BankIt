import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';
import { Client } from '@stomp/stompjs';
import { getUnreadCount } from '../api/bankit';
import { getToken } from '../api/client';
import type { LiveNotification } from '../types';
import { useToast } from './ToastContext';

interface NotificationState {
  unreadCount: number;
  refreshCount: () => Promise<void>;
  // grows by one with every live notification. Pages give it to useLoad, so they reload by themselves
  liveUpdates: number;
}

const NotificationContext = createContext<NotificationState>({
  unreadCount: 0,
  refreshCount: async () => {},
  liveUpdates: 0,
});

export function NotificationProvider({ children }: { children: ReactNode }) {
  const [unreadCount, setUnreadCount] = useState(0);
  const [liveUpdates, setLiveUpdates] = useState(0);
  const showToast = useToast();

  const refreshCount = useCallback(async () => {
    try {
      setUnreadCount((await getUnreadCount()).count);
    } catch {
      // only a number in the corner, so the user does not need to see this error
    }
  }, []);

  useEffect(() => {
    refreshCount();
  }, [refreshCount, liveUpdates]);

  // the live connection to the backend (STOMP over WebSocket), open as long as the user is logged in
  useEffect(() => {
    const protocol = window.location.protocol === 'https:' ? 'wss' : 'ws';

    const client = new Client({
      brokerURL: `${protocol}://${window.location.host}/ws/websocket`,
      connectHeaders: { Authorization: `Bearer ${getToken()}` },
      reconnectDelay: 5000,
      onConnect: () => {
        client.subscribe('/user/queue/alerts', (message) => {
          const notification: LiveNotification = JSON.parse(message.body);
          showToast('info', notification.message);
          setLiveUpdates((number) => number + 1);
        });
      },
    });

    client.activate();
    return () => {
      client.deactivate();
    };
  }, [showToast]);

  return (
    <NotificationContext.Provider value={{ unreadCount, refreshCount, liveUpdates }}>
      {children}
    </NotificationContext.Provider>
  );
}

export const useNotifications = () => useContext(NotificationContext);

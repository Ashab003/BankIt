import { ArrowDownLeft, Bell, Check, HandCoins, TriangleAlert, X, type LucideIcon } from 'lucide-react';
import { getNotifications, markAllAsRead, markAsRead } from '../api/bankit';
import PageHeader from '../components/PageHeader';
import { Empty, ErrorMessage, Loading } from '../components/States';
import { useNotifications } from '../context/NotificationContext';
import { useToast } from '../context/ToastContext';
import { useLoad } from '../hooks/useLoad';
import { formatDateTime } from '../utils/format';

const looks: Record<string, { icon: LucideIcon; color: string }> = {
  MONEY_RECEIVED: { icon: ArrowDownLeft, color: 'green' },
  PAYMENT_REQUEST: { icon: HandCoins, color: '' },
  PAYMENT_REQUEST_APPROVED: { icon: Check, color: 'green' },
  PAYMENT_REQUEST_REJECTED: { icon: X, color: 'red' },
  FRAUD_ALERT: { icon: TriangleAlert, color: 'red' },
};

export default function Notifications() {
  const { unreadCount, refreshCount, liveUpdates } = useNotifications();
  const { data, error, reload } = useLoad(() => getNotifications(), [liveUpdates]);
  const showToast = useToast();

  async function update(action: () => Promise<void>) {
    try {
      await action();
      await Promise.all([reload(), refreshCount()]);
    } catch (problem) {
      showToast('error', (problem as Error).message);
    }
  }

  return (
    <>
      <PageHeader title="Notifications" text={unreadCount > 0 ? `${unreadCount} unread` : 'You are all caught up.'}>
        {unreadCount > 0 && (
          <button className="button secondary" onClick={() => update(markAllAsRead)}>Mark all as read</button>
        )}
      </PageHeader>
      <section className="card">
        {error && <ErrorMessage message={error} onRetry={reload} />}
        {!data && !error && <Loading />}
        {data?.length === 0 && <Empty>No notifications yet.</Empty>}
        <ul className="list">
          {data?.map((item) => {
            const { icon: Icon, color } = looks[item.type] ?? { icon: Bell, color: '' };
            return (
              <li key={item.notificationId}>
                <div className="person">
                  <span className={`round-icon ${color}`}><Icon size={18} /></span>
                  <div>
                    <strong>{item.title}</strong>
                    <span>{item.message}</span>
                    <span className="muted">{formatDateTime(item.createdAt)}</span>
                  </div>
                </div>
                {!item.read && (
                  <div className="list-side">
                    <button className="link-button" onClick={() => update(() => markAsRead(item.notificationId))}>
                      Mark as read
                    </button>
                    <span className="unread-dot" title="Unread" />
                  </div>
                )}
              </li>
            );
          })}
        </ul>
      </section>
    </>
  );
}

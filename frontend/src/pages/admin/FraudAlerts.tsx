import { useState } from 'react';
import { getFraudAlerts, updateFraudStatus } from '../../api/bankit';
import PageHeader from '../../components/PageHeader';
import Pagination from '../../components/Pagination';
import { Empty, ErrorMessage, Loading } from '../../components/States';
import StatusBadge from '../../components/StatusBadge';
import { useNotifications } from '../../context/NotificationContext';
import { useToast } from '../../context/ToastContext';
import { useLoad } from '../../hooks/useLoad';
import type { FraudStatus } from '../../types';
import { formatDateTime, formatLabel, formatMoney } from '../../utils/format';

const statuses: FraudStatus[] = ['OPEN', 'UNDER_REVIEW', 'RESOLVED', 'FALSE_POSITIVE'];

export default function FraudAlerts() {
  const [status, setStatus] = useState<FraudStatus | ''>('');
  const [page, setPage] = useState(0);
  const [savingId, setSavingId] = useState<number | null>(null);
  const { liveUpdates } = useNotifications();
  const { data, error, reload } = useLoad(() => getFraudAlerts(status, page, 10), [status, page, liveUpdates]);
  const showToast = useToast();

  async function change(alertId: number, newStatus: FraudStatus) {
    setSavingId(alertId);
    try {
      await updateFraudStatus(alertId, newStatus);
      showToast('success', `Alert ${alertId} is now: ${formatLabel(newStatus)}.`);
      // the last alert of a filtered page has just left it, so go one page back
      if (status && data?.alerts.length === 1 && page > 0) setPage(page - 1);
      else await reload();
    } catch (problem) {
      showToast('error', (problem as Error).message);
    }
    setSavingId(null);
  }

  return (
    <>
      <PageHeader title="Fraud alerts" text="Transfers that looked unusual." />
      <section className="card">
        <div className="filters">
          <div className="field">
            <label htmlFor="status-filter">Status</label>
            <select id="status-filter" value={status} onChange={(event) => {
              setStatus(event.target.value as FraudStatus | '');
              setPage(0);
            }}>
              <option value="">All</option>
              {statuses.map((value) => <option key={value} value={value}>{formatLabel(value)}</option>)}
            </select>
          </div>
        </div>
        {error && <ErrorMessage message={error} onRetry={reload} />}
        {!data && !error && <Loading />}
        {data?.alerts.length === 0 && <Empty>No fraud alerts here.</Empty>}
        <ul className="list">
          {data?.alerts.map((alert) => (
            <li key={alert.alertId}>
              <div className="alert-text">
                <div className="list-side">
                  <strong>{formatLabel(alert.rule)}</strong>
                  <StatusBadge status={alert.severity} />
                  <StatusBadge status={alert.status} />
                </div>
                <p>{alert.description}</p>
                <p className="muted">
                  {formatMoney(alert.amount)} from {alert.senderName} ({alert.senderAccountNumber}) to{' '}
                  {alert.receiverName} ({alert.receiverAccountNumber})
                </p>
                <p className="muted">Transaction {alert.transactionId}, {formatDateTime(alert.createdAt)}</p>
              </div>
              <div className="field">
                <label htmlFor={`alert-${alert.alertId}`}>Change status</label>
                <select id={`alert-${alert.alertId}`} value={alert.status} disabled={savingId !== null}
                  onChange={(event) => change(alert.alertId, event.target.value as FraudStatus)}>
                  {/* an alert starts as open, the backend does not let it go back to open */}
                  {statuses.map((value) => (
                    <option key={value} value={value} disabled={value === 'OPEN'}>{formatLabel(value)}</option>
                  ))}
                </select>
              </div>
            </li>
          ))}
        </ul>
        {data && <Pagination page={page} totalPages={data.totalPages} onChange={setPage} />}
      </section>
    </>
  );
}

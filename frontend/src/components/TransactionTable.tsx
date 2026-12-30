import { useState } from 'react';
import { ArrowDownLeft, ArrowUpRight } from 'lucide-react';
import { getTransaction } from '../api/bankit';
import { useLoad } from '../hooks/useLoad';
import type { TransactionRow } from '../types';
import { formatDateTime, formatLabel, formatMoney } from '../utils/format';
import Modal from './Modal';
import { ErrorMessage, Loading } from './States';
import StatusBadge from './StatusBadge';

// used on the home page and on the transactions page
export default function TransactionTable({ rows }: { rows: TransactionRow[] }) {
  const [openId, setOpenId] = useState<number | null>(null);

  return (
    <>
      <table className="table">
        <thead>
          <tr>
            <th>Name</th>
            <th className="hide-small">Type</th>
            <th className="hide-small">Date</th>
            <th className="right">Amount</th>
            <th aria-label="Details" />
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => {
            const received = row.direction === 'RECEIVED';
            return (
              <tr key={row.transactionId}>
                <td>
                  <div className="person">
                    <span className={received ? 'round-icon green' : 'round-icon red'}>
                      {received ? <ArrowDownLeft size={18} /> : <ArrowUpRight size={18} />}
                    </span>
                    <div>
                      <strong>{received ? row.senderUsername : row.receiverUsername}</strong>
                      <span className="muted show-small">{formatDateTime(row.localDateTime)}</span>
                    </div>
                  </div>
                </td>
                <td className="hide-small">{formatLabel(row.transactionType)}</td>
                <td className="hide-small">{formatDateTime(row.localDateTime)}</td>
                <td className={received ? 'right amount received' : 'right amount'}>
                  {received ? '+' : '-'}
                  {formatMoney(row.amount)}
                </td>
                <td className="right">
                  <button className="link-button" onClick={() => setOpenId(row.transactionId)}>
                    Details
                  </button>
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>

      {openId !== null && <TransactionDetails id={openId} onClose={() => setOpenId(null)} />}
    </>
  );
}

function TransactionDetails({ id, onClose }: { id: number; onClose: () => void }) {
  const { data, error, reload } = useLoad(() => getTransaction(id), [id]);

  return (
    <Modal title="Transaction details" onClose={onClose}>
      {error && <ErrorMessage message={error} onRetry={reload} />}
      {!data && !error && <Loading />}
      {data && (
        <dl className="details">
          <dt>Amount</dt>
          <dd>{formatMoney(data.amount)}</dd>
          <dt>Type</dt>
          <dd>{formatLabel(data.transactionType)}</dd>
          <dt>Status</dt>
          <dd><StatusBadge status={data.status} /></dd>
          <dt>From account</dt>
          <dd>{data.senderAccountNumber}</dd>
          <dt>To account</dt>
          <dd>{data.receiverAccountNumber}</dd>
          <dt>Date</dt>
          <dd>{formatDateTime(data.transactionDate)}</dd>
          <dt>Reference</dt>
          <dd>{data.referenceNumber}</dd>
          <dt>Description</dt>
          <dd>{data.description || '-'}</dd>
        </dl>
      )}
    </Modal>
  );
}

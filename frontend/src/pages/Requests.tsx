import { useState, type FormEvent } from 'react';
import { useLocation } from 'react-router-dom';
import {
  approveRequest, cancelRequest, getIncomingRequests, getOutgoingRequests, getRequestCounts, rejectRequest,
  sendPaymentRequest,
} from '../api/bankit';
import Avatar from '../components/Avatar';
import ConfirmDialog from '../components/ConfirmDialog';
import Field from '../components/Field';
import PageHeader from '../components/PageHeader';
import { Empty, ErrorMessage, FormError, Loading } from '../components/States';
import StatusBadge from '../components/StatusBadge';
import { useNotifications } from '../context/NotificationContext';
import { useToast } from '../context/ToastContext';
import { useLoad } from '../hooks/useLoad';
import { formatDateTime, formatMoney } from '../utils/format';
import { checkAmount, checkRequired, onlyErrors } from '../utils/validate';

type Tab = 'incoming' | 'outgoing' | 'new';

export default function Requests() {
  // the home page can ask for another tab to be open first
  const location = useLocation();
  const [tab, setTab] = useState<Tab>(location.state?.tab ?? 'incoming');

  const tabs: { id: Tab; label: string }[] = [
    { id: 'incoming', label: 'To pay' },
    { id: 'outgoing', label: 'My requests' },
    { id: 'new', label: 'Request money' },
  ];

  return (
    <>
      <PageHeader title="Payment requests" text="Ask for money, or pay what others asked for." />
      <div className="tabs">
        {tabs.map(({ id, label }) => (
          <button key={id} aria-pressed={tab === id} onClick={() => setTab(id)}>{label}</button>
        ))}
      </div>
      {tab === 'incoming' && <Incoming />}
      {tab === 'outgoing' && <Outgoing />}
      {tab === 'new' && <NewRequest onSent={() => setTab('outgoing')} />}
    </>
  );
}

// what the confirm window should ask
interface Question {
  title: string;
  text: string;
  confirmLabel: string;
  danger?: boolean;
  done: string;
  action: () => Promise<void>;
}

function Incoming() {
  const { liveUpdates } = useNotifications();
  const { data, error, reload } = useLoad(() => getIncomingRequests(), [liveUpdates]);
  const [question, setQuestion] = useState<Question | null>(null);

  return (
    <section className="card">
      {error && <ErrorMessage message={error} onRetry={reload} />}
      {!data && !error && <Loading />}
      {data?.length === 0 && <Empty>Nobody is waiting for money from you.</Empty>}
      <ul className="list">
        {data?.map((item) => (
          <li key={item.requestId}>
            <div className="person">
              <Avatar name={item.fullName} />
              <div>
                <strong>{item.fullName}</strong>
                {item.note && <span className="muted">{item.note}</span>}
                <span className="muted">{formatDateTime(item.localDateTime)}</span>
              </div>
            </div>
            <div className="list-side">
              <span className="amount">{formatMoney(item.amount)}</span>
              <button className="button secondary small" onClick={() => setQuestion({
                title: 'Reject request',
                text: `Reject the request of ${item.fullName} for ${formatMoney(item.amount)}?`,
                confirmLabel: 'Reject',
                danger: true,
                done: 'The request was rejected.',
                action: () => rejectRequest(item.requestId),
              })}>Reject</button>
              <button className="button small" onClick={() => setQuestion({
                title: 'Pay request',
                text: `Pay ${formatMoney(item.amount)} to ${item.fullName}?`,
                confirmLabel: 'Pay',
                done: `${formatMoney(item.amount)} was sent to ${item.fullName}.`,
                action: () => approveRequest(item.requestId),
              })}>Pay</button>
            </div>
          </li>
        ))}
      </ul>
      <QuestionDialog question={question} onClose={() => setQuestion(null)} reload={reload} />
    </section>
  );
}

function Outgoing() {
  const { liveUpdates } = useNotifications();
  const { data, error, reload } = useLoad(async () => {
    const [requests, counts] = await Promise.all([getOutgoingRequests(), getRequestCounts()]);
    requests.sort((a, b) => b.createdAt.localeCompare(a.createdAt)); // newest first
    return { requests, counts };
  }, [liveUpdates]);
  const [question, setQuestion] = useState<Question | null>(null);

  if (!data) return <section className="card">{error ? <ErrorMessage message={error} onRetry={reload} /> : <Loading />}</section>;

  const { requests, counts } = data;

  return (
    <>
      <div className="stats">
        <div className="stat"><span className="muted">Pending</span><strong>{counts.pendingCount}</strong></div>
        <div className="stat"><span className="muted">Approved</span><strong>{counts.approveCount}</strong></div>
        <div className="stat"><span className="muted">Rejected</span><strong>{counts.rejectCount}</strong></div>
        <div className="stat"><span className="muted">Cancelled</span><strong>{counts.cancelCount}</strong></div>
      </div>
      <section className="card">
        {error && <ErrorMessage message={error} onRetry={reload} />}
        {requests.length === 0 && <Empty>You have not requested any money yet.</Empty>}
        <ul className="list">
          {requests.map((item) => (
            <li key={item.requestId}>
              <div className="person">
                <Avatar name={item.fullName} />
                <div>
                  <strong>{item.fullName}</strong>
                  {item.note && <span className="muted">{item.note}</span>}
                  <span className="muted">{formatDateTime(item.createdAt)}</span>
                </div>
              </div>
              <div className="list-side">
                {item.status === 'PENDING' && (
                  <button className="link-button danger" onClick={() => setQuestion({
                    title: 'Cancel request',
                    text: `Cancel your request to ${item.fullName} for ${formatMoney(item.amount)}?`,
                    confirmLabel: 'Cancel request',
                    danger: true,
                    done: 'The request was cancelled.',
                    action: () => cancelRequest(item.requestId),
                  })}>Cancel request</button>
                )}
                <StatusBadge status={item.status} />
                <span className="amount">{formatMoney(item.amount)}</span>
              </div>
            </li>
          ))}
        </ul>
        <QuestionDialog question={question} onClose={() => setQuestion(null)} reload={reload} />
      </section>
    </>
  );
}

function QuestionDialog({ question, onClose, reload }: {
  question: Question | null; onClose: () => void; reload: () => void;
}) {
  const showToast = useToast();
  if (!question) return null;

  return (
    <ConfirmDialog
      title={question.title}
      text={question.text}
      confirmLabel={question.confirmLabel}
      danger={question.danger}
      onConfirm={async () => {
        try {
          await question.action();
          showToast('success', question.done);
        } finally {
          reload(); // also after an error, the other person may have changed the request
        }
      }}
      onClose={onClose}
    />
  );
}

function NewRequest({ onSent }: { onSent: () => void }) {
  const [recipient, setRecipient] = useState('');
  const [amount, setAmount] = useState('');
  const [note, setNote] = useState('');
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const showToast = useToast();

  async function submit(event: FormEvent) {
    event.preventDefault();
    setError('');
    const found = onlyErrors({
      recipient: checkRequired(recipient, 'Enter an email or phone number'),
      amount: checkAmount(amount),
    });
    setErrors(found);
    if (Object.keys(found).length > 0) return;

    setBusy(true);
    try {
      const answer = await sendPaymentRequest({
        recipientIdentifier: recipient.trim(), amount: amount.trim(), note: note.trim(),
      });
      showToast('success', `Your request was sent to ${answer.requestedFromName}.`);
      onSent();
    } catch (problem) {
      setError((problem as Error).message);
      setBusy(false);
    }
  }

  return (
    <section className="card narrow">
      <form onSubmit={submit} noValidate>
        <Field label="Email or phone number" value={recipient}
          onChange={(event) => setRecipient(event.target.value)} error={errors.recipient} />
        <Field label="Amount (₹)" value={amount} inputMode="decimal" autoComplete="off"
          onChange={(event) => setAmount(event.target.value)} error={errors.amount} />
        <Field label="Note (optional)" value={note} maxLength={255} onChange={(event) => setNote(event.target.value)} />
        <FormError message={error} />
        <button className="button" disabled={busy}>{busy ? 'Sending…' : 'Send request'}</button>
      </form>
    </section>
  );
}

import { useState, type FormEvent } from 'react';
import { getAllAccounts, moveCash, setAccountFrozen } from '../../api/bankit';
import ConfirmDialog from '../../components/ConfirmDialog';
import Field from '../../components/Field';
import Modal from '../../components/Modal';
import PageHeader from '../../components/PageHeader';
import { Empty, ErrorMessage, FormError, Loading } from '../../components/States';
import StatusBadge from '../../components/StatusBadge';
import { useToast } from '../../context/ToastContext';
import { useIdempotencyKey } from '../../hooks/useIdempotencyKey';
import { useLoad } from '../../hooks/useLoad';
import type { AdminAccount } from '../../types';
import { formatMoney } from '../../utils/format';
import { checkAmount } from '../../utils/validate';

type CashType = 'deposit' | 'withdraw';

export default function AdminAccounts() {
  const { data, error, reload } = useLoad(() => getAllAccounts(), []);
  const [search, setSearch] = useState('');
  const [cash, setCash] = useState<{ type: CashType; account: AdminAccount } | null>(null);
  const [freezing, setFreezing] = useState<AdminAccount | null>(null);
  const showToast = useToast();

  const text = search.trim().toLowerCase();
  const accounts = data?.filter(
    (account) => account.fullName.toLowerCase().includes(text) || account.accountNumber.toLowerCase().includes(text),
  );
  const isFrozen = freezing?.status === 'FROZEN';

  return (
    <>
      <PageHeader title="Accounts" text="Deposit, withdraw and freeze customer accounts." />
      <section className="card">
        <div className="filters">
          <Field label="Search by name or account number" value={search} type="search"
            onChange={(event) => setSearch(event.target.value)} />
        </div>
        {error && <ErrorMessage message={error} onRetry={reload} />}
        {!data && !error && <Loading />}
        {accounts?.length === 0 && <Empty>No accounts found.</Empty>}
        {accounts && accounts.length > 0 && (
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th>Customer</th>
                  <th>Account number</th>
                  <th>Status</th>
                  <th className="right">Balance</th>
                  <th aria-label="Actions" />
                </tr>
              </thead>
              <tbody>
                {accounts.map((account) => (
                  <tr key={account.accountNumber}>
                    <td><strong>{account.fullName}</strong></td>
                    <td>{account.accountNumber}</td>
                    <td><StatusBadge status={account.status} /></td>
                    <td className="right amount">{formatMoney(account.balance)}</td>
                    <td>
                      <div className="actions">
                        <button className="link-button" onClick={() => setCash({ type: 'deposit', account })}>Deposit</button>
                        <button className="link-button" onClick={() => setCash({ type: 'withdraw', account })}>Withdraw</button>
                        <button className="link-button danger" onClick={() => setFreezing(account)}>
                          {account.status === 'FROZEN' ? 'Unfreeze' : 'Freeze'}
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {cash && <CashDialog {...cash} onClose={() => setCash(null)} onDone={reload} />}
      {freezing && (
        <ConfirmDialog
          title={isFrozen ? 'Unfreeze account' : 'Freeze account'}
          text={isFrozen
            ? `${freezing.fullName} will be able to use the account again.`
            : `${freezing.fullName} will not be able to send money until you unfreeze the account.`}
          confirmLabel={isFrozen ? 'Unfreeze' : 'Freeze'}
          danger={!isFrozen}
          onConfirm={async () => {
            await setAccountFrozen(freezing.accountNumber, !isFrozen);
            showToast('success', isFrozen ? 'The account is active again.' : 'The account is frozen.');
            reload();
          }}
          onClose={() => setFreezing(null)}
        />
      )}
    </>
  );
}

function CashDialog({ type, account, onClose, onDone }: {
  type: CashType; account: AdminAccount; onClose: () => void; onDone: () => void;
}) {
  const [amount, setAmount] = useState('');
  const [description, setDescription] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const idempotency = useIdempotencyKey();
  const showToast = useToast();
  const label = type === 'deposit' ? 'Deposit' : 'Withdraw';

  async function submit(event: FormEvent) {
    event.preventDefault();
    const problem = checkAmount(amount);
    if (problem) return setError(problem);

    setBusy(true);
    setError('');
    try {
      const cash = { accountNumber: account.accountNumber, amount: amount.trim(), description: description.trim() };
      await moveCash(type, cash, idempotency.keyFor(cash));
      showToast('success', `${formatMoney(amount)} was ${type === 'deposit' ? 'deposited' : 'withdrawn'}.`);
      onDone();
      onClose();
    } catch (failure) {
      setError((failure as Error).message);
      setBusy(false);
    }
  }

  return (
    <Modal title={`${label} cash`} onClose={busy ? () => {} : onClose}>
      <form onSubmit={submit} noValidate>
        <p>{account.fullName}, account {account.accountNumber}<br />
          <span className="muted">Balance {formatMoney(account.balance)}</span></p>
        <Field label="Amount (₹)" value={amount} inputMode="decimal" autoComplete="off"
          onChange={(event) => setAmount(event.target.value)} />
        <Field label="Description (optional)" value={description} maxLength={255}
          onChange={(event) => setDescription(event.target.value)} />
        <FormError message={error} />
        <button className="button" disabled={busy}>{busy ? 'Please wait…' : label}</button>
      </form>
    </Modal>
  );
}

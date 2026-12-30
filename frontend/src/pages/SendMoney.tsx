import { useState, type FormEvent } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { getBeneficiaries, transferMoney } from '../api/bankit';
import ConfirmDialog from '../components/ConfirmDialog';
import Field from '../components/Field';
import PageHeader from '../components/PageHeader';
import StatusBadge from '../components/StatusBadge';
import { useIdempotencyKey } from '../hooks/useIdempotencyKey';
import { useLoad } from '../hooks/useLoad';
import type { Transaction, TransactionCategory } from '../types';
import { formatDateTime, formatLabel, formatMoney } from '../utils/format';
import { checkAmount, checkRequired, onlyErrors } from '../utils/validate';

const quickAmounts = ['500', '1000', '2000', '5000'];
const categories: TransactionCategory[] = [
  'FOOD', 'SHOPPING', 'RENT', 'BILLS', 'TRAVEL', 'HEALTH', 'ENTERTAINMENT', 'OTHER',
];

export default function SendMoney() {
  // the beneficiaries page passes the email of the chosen person
  const location = useLocation();
  const [recipient, setRecipient] = useState<string>(location.state?.recipient ?? '');
  const [amount, setAmount] = useState('');
  const [description, setDescription] = useState('');
  const [category, setCategory] = useState<TransactionCategory | ''>('');
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [confirming, setConfirming] = useState(false);
  const [receipt, setReceipt] = useState<Transaction | null>(null);
  const beneficiaries = useLoad(() => getBeneficiaries(), []);
  const idempotency = useIdempotencyKey();

  const chosen = beneficiaries.data?.find((person) => person.email === recipient);

  function changeRecipient(value: string) {
    setRecipient(value);
    setErrors({ ...errors, recipient: '' });
  }

  function changeAmount(value: string) {
    setAmount(value);
    setErrors({ ...errors, amount: '' });
  }

  function submit(event: FormEvent) {
    event.preventDefault();
    const found = onlyErrors({
      recipient: checkRequired(recipient, 'Enter an email or phone number'),
      amount: checkAmount(amount),
    });
    setErrors(found);
    if (Object.keys(found).length === 0) setConfirming(true);
  }

  async function send() {
    const payment = {
      recipientIdentifier: recipient.trim(),
      amount: amount.trim(),
      description: description.trim(),
    };
    // the key is made without the category. If the connection was lost and only the category is
    // changed after that, it is still the same payment and the money is not sent twice
    setReceipt(await transferMoney({ ...payment, category: category || null }, idempotency.keyFor(payment)));
    idempotency.finish();
  }

  function startAgain() {
    setReceipt(null);
    setRecipient('');
    setAmount('');
    setDescription('');
    setCategory('');
  }

  if (receipt) {
    return (
      <>
        <PageHeader title="Money sent" />
        <section className="card narrow">
          <p className="notice success" role="status">
            {formatMoney(receipt.amount)} was sent to {chosen?.fullName ?? recipient}.
          </p>
          <dl className="details">
            <dt>Status</dt>
            <dd><StatusBadge status={receipt.status} /></dd>
            <dt>To account</dt>
            <dd>{receipt.receiverAccountNumber}</dd>
            <dt>Date</dt>
            <dd>{formatDateTime(receipt.transactionDate)}</dd>
            <dt>Reference</dt>
            <dd>{receipt.referenceNumber}</dd>
          </dl>
          <div className="buttons receipt-buttons">
            <button className="button" onClick={startAgain}>Send again</button>
            <Link className="button secondary" to="/">Go to home</Link>
          </div>
        </section>
      </>
    );
  }

  return (
    <>
      <PageHeader title="Send money" text="To anyone with a BankIt account." />
      <section className="card narrow">
        <form onSubmit={submit} noValidate>
          {beneficiaries.data && beneficiaries.data.length > 0 && (
            <div className="field">
              <label htmlFor="beneficiary">Choose a beneficiary</label>
              <select id="beneficiary" value={chosen?.email ?? ''} onChange={(event) => changeRecipient(event.target.value)}>
                <option value="">Someone else</option>
                {beneficiaries.data.map((person) => (
                  <option key={person.beneficiaryId} value={person.email}>
                    {person.nickName ? `${person.nickName} (${person.fullName})` : person.fullName}
                  </option>
                ))}
              </select>
            </div>
          )}
          <Field label="Recipient's email or phone number" value={recipient}
            onChange={(event) => changeRecipient(event.target.value)} error={errors.recipient} />
          <Field label="Amount (₹)" value={amount} inputMode="decimal" autoComplete="off"
            onChange={(event) => changeAmount(event.target.value)} error={errors.amount} />
          <div className="buttons">
            {quickAmounts.map((value) => (
              <button key={value} type="button" className="button secondary small" onClick={() => changeAmount(value)}>
                ₹{Number(value).toLocaleString('en-IN')}
              </button>
            ))}
          </div>
          <Field label="Description (optional)" value={description} maxLength={255}
            onChange={(event) => setDescription(event.target.value)} />
          <div className="field">
            <label htmlFor="category">Category (optional)</label>
            <select id="category" value={category} aria-describedby="category-hint"
              onChange={(event) => setCategory(event.target.value as TransactionCategory | '')}>
              <option value="">No category</option>
              {categories.map((name) => <option key={name} value={name}>{formatLabel(name)}</option>)}
            </select>
            <p id="category-hint" className="field-hint">
              Lets the assistant show what you spend on. The recipient does not see it.
            </p>
          </div>
          <button className="button">Continue</button>
        </form>
      </section>

      {confirming && (
        <ConfirmDialog
          title="Check the details"
          text={
            <dl className="details">
              <dt>To</dt>
              <dd>{chosen ? `${chosen.fullName} (${recipient})` : recipient}</dd>
              <dt>Amount</dt>
              <dd>{formatMoney(amount)}</dd>
              <dt>Description</dt>
              <dd>{description.trim() || '-'}</dd>
              <dt>Category</dt>
              <dd>{category ? formatLabel(category) : '-'}</dd>
            </dl>
          }
          confirmLabel="Send money"
          onConfirm={send}
          onClose={() => setConfirming(false)}
        />
      )}
    </>
  );
}

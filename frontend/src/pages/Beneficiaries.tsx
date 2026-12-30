import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { Send, UserPlus } from 'lucide-react';
import { addBeneficiary, findAccount, getBeneficiaries, removeBeneficiary, updateNickName } from '../api/bankit';
import Avatar from '../components/Avatar';
import ConfirmDialog from '../components/ConfirmDialog';
import Field from '../components/Field';
import Modal from '../components/Modal';
import PageHeader from '../components/PageHeader';
import { Empty, ErrorMessage, FormError, Loading } from '../components/States';
import { useToast } from '../context/ToastContext';
import { useLoad } from '../hooks/useLoad';
import type { Beneficiary, BeneficiarySearchResult } from '../types';

export default function Beneficiaries() {
  const { data, error, reload } = useLoad(() => getBeneficiaries(), []);
  const [adding, setAdding] = useState(false);
  const [editing, setEditing] = useState<Beneficiary | null>(null);
  const [removing, setRemoving] = useState<Beneficiary | null>(null);
  const navigate = useNavigate();
  const showToast = useToast();

  return (
    <>
      <PageHeader title="Beneficiaries" text="People you often send money to.">
        <button className="button" onClick={() => setAdding(true)}><UserPlus size={18} /> Add beneficiary</button>
      </PageHeader>

      <section className="card">
        {error && <ErrorMessage message={error} onRetry={reload} />}
        {!data && !error && <Loading />}
        {data?.length === 0 && <Empty>You have no beneficiaries yet. Add one with their account number.</Empty>}
        <ul className="list">
          {data?.map((person) => (
            <li key={person.beneficiaryId}>
              <div className="person">
                <Avatar name={person.fullName} />
                <div>
                  <strong>{person.nickName ? `${person.nickName} (${person.fullName})` : person.fullName}</strong>
                  <span className="muted">{person.email}</span>
                  <span className="muted">Account {person.accountNumber}</span>
                </div>
              </div>
              <div className="list-side">
                <button className="link-button" onClick={() => setEditing(person)}>Edit nickname</button>
                <button className="link-button danger" onClick={() => setRemoving(person)}>Remove</button>
                <button className="button small"
                  onClick={() => navigate('/send-money', { state: { recipient: person.email } })}>
                  <Send size={16} /> Send money
                </button>
              </div>
            </li>
          ))}
        </ul>
      </section>

      {adding && <AddBeneficiary onClose={() => setAdding(false)} onAdded={reload} />}
      {editing && <EditNickName person={editing} onClose={() => setEditing(null)} onSaved={reload} />}
      {removing && (
        <ConfirmDialog
          title="Remove beneficiary"
          text={`Remove ${removing.fullName} from your beneficiaries?`}
          confirmLabel="Remove"
          danger
          onConfirm={async () => {
            await removeBeneficiary(removing.beneficiaryId);
            showToast('success', `${removing.fullName} was removed.`);
            reload();
          }}
          onClose={() => setRemoving(null)}
        />
      )}
    </>
  );
}

// first find the account, then check the name and add it
function AddBeneficiary({ onClose, onAdded }: { onClose: () => void; onAdded: () => void }) {
  const [accountNumber, setAccountNumber] = useState('');
  const [nickName, setNickName] = useState('');
  const [found, setFound] = useState<BeneficiarySearchResult | null>(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const showToast = useToast();

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (!accountNumber.trim()) return setError('Enter an account number');

    setBusy(true);
    setError('');
    try {
      if (!found) {
        setFound(await findAccount(accountNumber.trim()));
      } else {
        await addBeneficiary(found.accountNumber, nickName.trim());
        showToast('success', `${found.fullName} was added.`);
        onAdded();
        onClose();
        return;
      }
    } catch (problem) {
      setError((problem as Error).message);
    }
    setBusy(false);
  }

  return (
    <Modal title="Add beneficiary" onClose={onClose}>
      <form onSubmit={submit} noValidate>
        <Field label="Account number" value={accountNumber} autoComplete="off"
          onChange={(event) => {
            setAccountNumber(event.target.value);
            setFound(null); // a different number needs a new search
          }} />
        {found && (
          <>
            <div className="person">
              <Avatar name={found.fullName} />
              <div>
                <strong>{found.fullName}</strong>
                <span className="muted">{found.email}</span>
              </div>
            </div>
            <Field label="Nickname (optional)" value={nickName} maxLength={100}
              onChange={(event) => setNickName(event.target.value)} />
          </>
        )}
        <FormError message={error} />
        <button className="button" disabled={busy}>
          {busy ? 'Please wait…' : found ? 'Add beneficiary' : 'Find account'}
        </button>
      </form>
    </Modal>
  );
}

function EditNickName({ person, onClose, onSaved }: { person: Beneficiary; onClose: () => void; onSaved: () => void }) {
  const [nickName, setNickName] = useState(person.nickName ?? '');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const showToast = useToast();

  async function submit(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    try {
      await updateNickName(person.beneficiaryId, nickName.trim());
      showToast('success', 'Nickname saved.');
      onSaved();
      onClose();
    } catch (problem) {
      setError((problem as Error).message);
      setBusy(false);
    }
  }

  return (
    <Modal title="Edit nickname" onClose={onClose}>
      <form onSubmit={submit} noValidate>
        <Field label={`Nickname for ${person.fullName}`} value={nickName} maxLength={100}
          hint="Leave it empty to use the full name" onChange={(event) => setNickName(event.target.value)} />
        <FormError message={error} />
        <button className="button" disabled={busy}>{busy ? 'Saving…' : 'Save'}</button>
      </form>
    </Modal>
  );
}

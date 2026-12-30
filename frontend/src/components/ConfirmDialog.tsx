import { useState, type ReactNode } from 'react';
import Modal from './Modal';
import { FormError } from './States';

interface Props {
  title: string;
  text: ReactNode;
  confirmLabel: string;
  danger?: boolean;
  onConfirm: () => Promise<void>; // if this fails, the message is shown and the window stays open
  onClose: () => void;
}

// asks "are you sure?" before something important
export default function ConfirmDialog({ title, text, confirmLabel, danger, onConfirm, onClose }: Props) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  async function confirm() {
    setBusy(true);
    setError('');
    try {
      await onConfirm();
      onClose();
    } catch (problem) {
      setError((problem as Error).message);
      setBusy(false);
    }
  }

  return (
    <Modal title={title} onClose={busy ? () => {} : onClose}>
      <div className="dialog-text">{text}</div>
      <FormError message={error} />
      <div className="buttons end">
        <button className="button secondary" onClick={onClose} disabled={busy}>
          Go back
        </button>
        <button className={danger ? 'button danger' : 'button'} onClick={confirm} disabled={busy}>
          {busy ? 'Please wait…' : confirmLabel}
        </button>
      </div>
    </Modal>
  );
}

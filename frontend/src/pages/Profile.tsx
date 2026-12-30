import { useState, type FormEvent } from 'react';
import { changePassword, updateMyProfile } from '../api/bankit';
import { ApiError } from '../api/client';
import Field from '../components/Field';
import PageHeader from '../components/PageHeader';
import { FormError } from '../components/States';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { checkEmail, checkPassword, checkRequired, onlyErrors } from '../utils/validate';

export default function Profile() {
  return (
    <>
      <PageHeader title="Profile" text="Your details and your password." />
      <div className="columns">
        <DetailsForm />
        <PasswordForm />
      </div>
    </>
  );
}

function DetailsForm() {
  const { user, setUser } = useAuth();
  const [fullName, setFullName] = useState(user!.fullName);
  const [email, setEmail] = useState(user!.email);
  const [phoneNumber, setPhoneNumber] = useState(user!.phoneNumber ?? '');
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const showToast = useToast();

  function checkPhone() {
    if (!phoneNumber.trim()) return user!.phoneNumber ? 'A saved phone number can be changed, but not removed' : '';
    return /^\+?[0-9]{10,15}$/.test(phoneNumber.trim()) ? '' : 'Phone number must be 10 to 15 digits';
  }

  async function submit(event: FormEvent) {
    event.preventDefault();
    setError('');
    const found = onlyErrors({
      fullName: checkRequired(fullName, 'Enter your full name'),
      email: checkEmail(email),
      phoneNumber: checkPhone(),
    });
    setErrors(found);
    if (Object.keys(found).length > 0) return;

    setBusy(true);
    try {
      setUser(await updateMyProfile({
        fullName: fullName.trim(), email: email.trim(), phoneNumber: phoneNumber.trim(),
      }));
      showToast('success', 'Your details were saved.');
    } catch (problem) {
      const fields = problem instanceof ApiError ? problem.fields : {};
      setErrors(fields);
      if (Object.keys(fields).length === 0) setError((problem as Error).message);
    }
    setBusy(false);
  }

  return (
    <section className="card">
      <div className="card-head"><h2>Your details</h2></div>
      <form onSubmit={submit} noValidate>
        <Field label="Username" value={user!.username} disabled hint="The username cannot be changed" />
        <Field label="Full name" value={fullName} maxLength={100} autoComplete="name"
          onChange={(event) => setFullName(event.target.value)} error={errors.fullName} />
        <Field label="Email" type="email" value={email} maxLength={100} autoComplete="email"
          onChange={(event) => setEmail(event.target.value)} error={errors.email} />
        <Field label="Phone number" type="tel" value={phoneNumber} maxLength={16} autoComplete="tel"
          onChange={(event) => setPhoneNumber(event.target.value)} error={errors.phoneNumber}
          hint="Others can send you money with this number" />
        <FormError message={error} />
        <button className="button" disabled={busy}>{busy ? 'Saving…' : 'Save details'}</button>
      </form>
    </section>
  );
}

function PasswordForm() {
  const { endSession } = useAuth();
  const [current, setCurrent] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirm, setConfirm] = useState('');
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const showToast = useToast();

  async function submit(event: FormEvent) {
    event.preventDefault();
    setError('');
    const found = onlyErrors({
      current: current ? '' : 'Enter your current password',
      newPassword: checkPassword(newPassword),
      confirm: newPassword === confirm ? '' : 'The passwords do not match',
    });
    setErrors(found);
    if (Object.keys(found).length > 0) return;

    setBusy(true);
    try {
      await changePassword(current, newPassword, confirm);
      // the backend ends the login after a password change
      showToast('success', 'Your password was changed. Please sign in again.');
      endSession();
    } catch (problem) {
      setError((problem as Error).message);
      setBusy(false);
    }
  }

  return (
    <section className="card">
      <div className="card-head"><h2>Change password</h2></div>
      <form onSubmit={submit} noValidate>
        <Field label="Current password" type="password" value={current} autoComplete="current-password"
          onChange={(event) => setCurrent(event.target.value)} error={errors.current} />
        <Field label="New password" type="password" value={newPassword} autoComplete="new-password"
          onChange={(event) => setNewPassword(event.target.value)} error={errors.newPassword}
          hint="At least 8 characters" />
        <Field label="Confirm new password" type="password" value={confirm} autoComplete="new-password"
          onChange={(event) => setConfirm(event.target.value)} error={errors.confirm} />
        <p className="muted">You will need to sign in again afterwards.</p>
        <FormError message={error} />
        <button className="button" disabled={busy}>{busy ? 'Saving…' : 'Change password'}</button>
      </form>
    </section>
  );
}

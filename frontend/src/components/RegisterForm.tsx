import { useState, type FormEvent } from 'react';
import type { RegisterData } from '../api/bankit';
import { ApiError } from '../api/client';
import { checkEmail, checkPassword, checkRequired, onlyErrors } from '../utils/validate';
import Field from './Field';
import { FormError } from './States';

interface Props {
  buttonLabel: string;
  onRegister: (data: RegisterData) => Promise<void>;
}

const emptyForm = { fullName: '', username: '', email: '', password: '', confirmPassword: '' };

// used on the sign up page, and by admins to add another admin
export default function RegisterForm({ buttonLabel, onRegister }: Props) {
  const [form, setForm] = useState(emptyForm);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  function change(field: keyof typeof emptyForm, value: string) {
    setForm({ ...form, [field]: value });
    setErrors({ ...errors, [field]: '' });
  }

  async function submit(event: FormEvent) {
    event.preventDefault();
    setError('');

    const found = onlyErrors({
      fullName: checkRequired(form.fullName, 'Enter the full name'),
      username: form.username.includes('@')
        ? 'Username cannot contain @'
        : checkRequired(form.username, 'Enter a username'),
      email: checkEmail(form.email),
      password: checkPassword(form.password),
      confirmPassword: form.password === form.confirmPassword ? '' : 'The passwords do not match',
    });
    setErrors(found);
    if (Object.keys(found).length > 0) return;

    setBusy(true);
    try {
      await onRegister({
        fullName: form.fullName.trim(),
        username: form.username.trim(),
        email: form.email.trim(),
        password: form.password,
      });
    } catch (problem) {
      const fields = problem instanceof ApiError ? problem.fields : {};
      setErrors(fields);
      if (Object.keys(fields).length === 0) setError((problem as Error).message);
      setBusy(false);
    }
  }

  return (
    <form onSubmit={submit} noValidate>
      <Field label="Full name" value={form.fullName} maxLength={100} autoComplete="name"
        onChange={(event) => change('fullName', event.target.value)} error={errors.fullName} />
      <Field label="Username" value={form.username} maxLength={50} autoComplete="username"
        onChange={(event) => change('username', event.target.value)} error={errors.username} />
      <Field label="Email" type="email" value={form.email} maxLength={100} autoComplete="email"
        onChange={(event) => change('email', event.target.value)} error={errors.email} />
      <Field label="Password" type="password" value={form.password} autoComplete="new-password"
        onChange={(event) => change('password', event.target.value)} error={errors.password}
        hint="At least 8 characters" />
      <Field label="Confirm password" type="password" value={form.confirmPassword} autoComplete="new-password"
        onChange={(event) => change('confirmPassword', event.target.value)} error={errors.confirmPassword} />
      <FormError message={error} />
      <button className="button wide" disabled={busy}>
        {busy ? 'Please wait…' : buttonLabel}
      </button>
    </form>
  );
}

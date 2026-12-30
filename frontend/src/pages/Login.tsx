import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { ApiError } from '../api/client';
import AuthLayout from '../components/AuthLayout';
import Field from '../components/Field';
import { FormError } from '../components/States';
import { useAuth } from '../context/AuthContext';

export default function Login() {
  const { login } = useAuth();
  const [usernameOrEmail, setUsernameOrEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit(event: FormEvent) {
    event.preventDefault();

    if (!usernameOrEmail.trim() || !password) {
      setError('Enter your username or email and your password');
      return;
    }

    setBusy(true);
    setError('');
    try {
      await login(usernameOrEmail.trim(), password); // App.tsx then opens the home page
    } catch (problem) {
      const wrongLogin = problem instanceof ApiError && problem.status === 401;
      setError(wrongLogin ? 'Incorrect username or password' : (problem as Error).message);
      setBusy(false);
    }
  }

  return (
    <AuthLayout title="Welcome back" text="Sign in to continue.">
      <form onSubmit={submit} noValidate>
        <Field
          label="Username or email"
          value={usernameOrEmail}
          onChange={(event) => setUsernameOrEmail(event.target.value)}
          autoComplete="username"
          autoFocus
        />
        <Field
          label="Password"
          type="password"
          value={password}
          onChange={(event) => setPassword(event.target.value)}
          autoComplete="current-password"
        />
        <FormError message={error} />
        <button className="button wide" disabled={busy}>
          {busy ? 'Signing in…' : 'Sign in'}
        </button>
      </form>
      <p><Link to="/forgot-password">Forgot password?</Link></p>
      <p className="muted">Don't have an account? <Link to="/signup">Sign up</Link></p>
    </AuthLayout>
  );
}

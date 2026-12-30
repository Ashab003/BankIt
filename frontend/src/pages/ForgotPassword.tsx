import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { resetPassword, sendOtp, verifyOtp } from '../api/bankit';
import AuthLayout from '../components/AuthLayout';
import Field from '../components/Field';
import { FormError } from '../components/States';
import { useToast } from '../context/ToastContext';
import { checkEmail, checkPassword } from '../utils/validate';

const RESEND_SECONDS = 30; // the backend sends a new code only after 30 seconds

const texts = {
  email: { title: 'Forgot password', text: 'Enter your email and we will send you a code.' },
  code: { title: 'Enter the code', text: 'The 6-digit code works for 5 minutes.' },
  password: { title: 'Set a new password', text: 'Finish this within 5 minutes.' },
};

// three steps: email -> code from the mail -> new password
export default function ForgotPassword() {
  const [step, setStep] = useState<'email' | 'code' | 'password'>('email');
  const [email, setEmail] = useState('');
  const [otp, setOtp] = useState('');
  const [resetToken, setResetToken] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [secondsLeft, setSecondsLeft] = useState(0);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const navigate = useNavigate();
  const showToast = useToast();

  // counts down to 0, then the code can be sent again
  useEffect(() => {
    if (secondsLeft === 0) return;
    const timer = setTimeout(() => setSecondsLeft(secondsLeft - 1), 1000);
    return () => clearTimeout(timer);
  }, [secondsLeft]);

  // runs one step, and shows its error if it fails
  async function run(action: () => Promise<void>) {
    setBusy(true);
    setError('');
    try {
      await action();
    } catch (problem) {
      setError((problem as Error).message);
    }
    setBusy(false);
  }

  async function sendCode() {
    const answer = await sendOtp(email.trim());
    setMessage(answer.message);
    setOtp('');
    setSecondsLeft(RESEND_SECONDS);
    setStep('code');
  }

  async function checkCode() {
    const answer = await verifyOtp(email.trim(), otp);
    if (answer.status !== 'VALID' || !answer.resetToken) throw new Error('This code is not correct');
    setResetToken(answer.resetToken);
    setStep('password');
  }

  async function savePassword() {
    await resetPassword(email.trim(), newPassword, resetToken);
    showToast('success', 'Your password was changed. You can sign in now.');
    navigate('/login');
  }

  function submit(event: FormEvent) {
    event.preventDefault();

    if (step === 'email') {
      const problem = checkEmail(email);
      return problem ? setError(problem) : run(sendCode);
    }
    if (step === 'code') {
      return otp.length !== 6 ? setError('Enter the 6-digit code') : run(checkCode);
    }
    const problem = checkPassword(newPassword) || (newPassword === confirmPassword ? '' : 'The passwords do not match');
    return problem ? setError(problem) : run(savePassword);
  }

  return (
    <AuthLayout {...texts[step]}>
      <form onSubmit={submit} noValidate>
        {step === 'email' && (
          <Field key="email" label="Email" type="email" value={email} autoComplete="email" autoFocus
            onChange={(event) => setEmail(event.target.value)} />
        )}

        {step === 'code' && (
          <>
            <p className="notice success">{message}</p>
            <Field key="code" label="Code" value={otp} inputMode="numeric" autoComplete="one-time-code" autoFocus
              onChange={(event) => setOtp(event.target.value.replace(/\D/g, '').slice(0, 6))} />
          </>
        )}

        {step === 'password' && (
          <>
            <Field key="new" label="New password" type="password" value={newPassword} autoComplete="new-password"
              autoFocus hint="At least 8 characters" onChange={(event) => setNewPassword(event.target.value)} />
            <Field key="confirm" label="Confirm new password" type="password" value={confirmPassword}
              autoComplete="new-password" onChange={(event) => setConfirmPassword(event.target.value)} />
          </>
        )}

        <FormError message={error} />
        <button className="button wide" disabled={busy}>
          {busy ? 'Please wait…' : { email: 'Send code', code: 'Check code', password: 'Save password' }[step]}
        </button>
      </form>

      {step !== 'email' && (
        <p>
          <button className="link-button" disabled={busy || secondsLeft > 0} onClick={() => run(sendCode)}>
            {secondsLeft > 0 ? `Send a new code in ${secondsLeft}s` : 'Send a new code'}
          </button>
        </p>
      )}
      <p><Link to="/login">Back to sign in</Link></p>
    </AuthLayout>
  );
}

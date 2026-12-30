import { Link, useNavigate } from 'react-router-dom';
import { registerUser, type RegisterData } from '../api/bankit';
import AuthLayout from '../components/AuthLayout';
import RegisterForm from '../components/RegisterForm';
import { useToast } from '../context/ToastContext';

export default function SignUp() {
  const navigate = useNavigate();
  const showToast = useToast();

  async function register(data: RegisterData) {
    await registerUser(data);
    showToast('success', 'Your account is ready. You can sign in now.');
    navigate('/login');
  }

  return (
    <AuthLayout title="Create your account" text="Your bank account is opened right away.">
      <RegisterForm buttonLabel="Create account" onRegister={register} />
      <p className="muted">Already have an account? <Link to="/login">Sign in</Link></p>
    </AuthLayout>
  );
}

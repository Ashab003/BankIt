import { useEffect, type ReactNode } from 'react';
import Logo from './Logo';

interface Props {
  title: string;
  text: string;
  children: ReactNode;
}

// login, sign up and forgot password share this: blue on the left, the form on the right
export default function AuthLayout({ title, text, children }: Props) {
  useEffect(() => {
    document.title = `${title} | BankIt`;
  }, [title]);

  return (
    <div className="auth">
      <div className="auth-side">
        <Logo />
        <div>
          <p className="auth-heading">Everyday banking, kept simple.</p>
          <p>Send money, request payments and keep track of every rupee in one place.</p>
        </div>
      </div>

      <main className="auth-main">
        <div className="auth-form">
          <h1>{title}</h1>
          <p className="muted">{text}</p>
          {children}
        </div>
      </main>
    </div>
  );
}

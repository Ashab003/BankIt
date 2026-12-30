import type { ReactNode } from 'react';

// what a page shows when there is no data to show

export function Loading() {
  return (
    <p className="state" role="status">
      Loading…
    </p>
  );
}

export function Empty({ children }: { children: ReactNode }) {
  return <div className="state">{children}</div>;
}

export function ErrorMessage({ message, onRetry }: { message: string; onRetry: () => void }) {
  return (
    <div className="state" role="alert">
      <p>{message}</p>
      <button className="button secondary" onClick={onRetry}>
        Try again
      </button>
    </div>
  );
}

// the red box above the button of a form
export function FormError({ message }: { message: string }) {
  if (!message) return null;
  return (
    <p className="form-error" role="alert">
      {message}
    </p>
  );
}

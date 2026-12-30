// The same rules the backend has, so the user sees a mistake before sending the form.
// Each function returns the message to show, or an empty string when the value is fine.

export function checkAmount(amount: string) {
  if (!amount.trim()) return 'Enter an amount';
  if (!/^\d{1,16}(\.\d{1,2})?$/.test(amount.trim())) return 'Enter a valid amount with at most 2 decimals';
  if (Number(amount) <= 0) return 'Amount must be greater than zero';
  return '';
}

export function checkEmail(email: string) {
  if (!email.trim()) return 'Enter your email';
  if (!/^[^\s@]+@[^\s@]+$/.test(email.trim())) return 'Enter a valid email';
  return '';
}

export function checkPassword(password: string) {
  if (password.length < 8 || password.length > 72) return 'Password must be 8 to 72 characters long';
  return '';
}

export const checkRequired = (value: string, message: string) => (value.trim() ? '' : message);

// removes the fields without a mistake, so an empty object means the form is fine
export function onlyErrors(errors: Record<string, string>) {
  return Object.fromEntries(Object.entries(errors).filter(([, message]) => message));
}

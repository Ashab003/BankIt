const rupees = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' });
const dateTime = new Intl.DateTimeFormat('en-IN', { dateStyle: 'medium', timeStyle: 'short' });
const dateOnly = new Intl.DateTimeFormat('en-IN', { dateStyle: 'medium' });

// 12000 -> ₹12,000.00
export const formatMoney = (amount: number | string) => rupees.format(Number(amount));

export const formatDateTime = (value: string) => dateTime.format(new Date(value));

export const formatDate = (value: string) => dateOnly.format(new Date(value));

// UNDER_REVIEW -> Under review
export function formatLabel(value: string) {
  const text = value.replaceAll('_', ' ').toLowerCase();
  return text.charAt(0).toUpperCase() + text.slice(1);
}

// "Cristiano Ronaldo" -> "CR"
export function initials(name: string) {
  const words = name.trim().split(/\s+/);
  const first = words[0]?.charAt(0) ?? '';
  const last = words.length > 1 ? words[words.length - 1].charAt(0) : '';
  return (first + last).toUpperCase();
}

// a date as yyyy-MM-dd in the user's own time zone, the format date inputs and the backend use
export function toDateInput(date: Date) {
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${date.getFullYear()}-${month}-${day}`;
}

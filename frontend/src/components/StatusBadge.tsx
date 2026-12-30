import { formatLabel } from '../utils/format';

const colors: Record<string, string> = {
  ACTIVE: 'green',
  APPROVED: 'green',
  SUCCESS: 'green',
  RESOLVED: 'green',
  PENDING: 'amber',
  UNDER_REVIEW: 'amber',
  MEDIUM: 'amber',
  OPEN: 'red',
  HIGH: 'red',
  REJECTED: 'red',
  FROZEN: 'red',
  DELETED: 'red',
};

export default function StatusBadge({ status }: { status: string }) {
  return <span className={`badge ${colors[status] ?? 'grey'}`}>{formatLabel(status)}</span>;
}

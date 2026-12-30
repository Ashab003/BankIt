import { useState, type FormEvent } from 'react';
import { getAllLogs, getLogsBetween, getLogsByAction, getLogsByUser, getRecentLogs } from '../../api/bankit';
import Field from '../../components/Field';
import PageHeader from '../../components/PageHeader';
import Pagination from '../../components/Pagination';
import { Empty, ErrorMessage, Loading } from '../../components/States';
import { useLoad } from '../../hooks/useLoad';
import { formatDateTime, formatLabel, toDateInput } from '../../utils/format';

// the same names as the AuditAction enum in the backend
const actions = [
  'ADMIN_REGISTERED', 'USER_REGISTERED', 'USER_LOGIN', 'USER_LOGOUT', 'PASSWORD_CHANGED', 'ACCOUNT_CREATED',
  'BENEFICIARY_ADDED', 'BENEFICIARY_REMOVED', 'MONEY_TRANSFERRED', 'DEPOSIT', 'WITHDRAWAL', 'PROFILE_UPDATED',
  'USER_DELETED',
];

const PAGE_SIZE = 20;

type FilterType = 'recent' | 'all' | 'action' | 'user' | 'dates';

export default function AuditLogs() {
  const today = toDateInput(new Date());
  const [type, setType] = useState<FilterType>('recent');
  const [action, setAction] = useState(actions[0]);
  const [userId, setUserId] = useState('');
  const [from, setFrom] = useState(today);
  const [to, setTo] = useState(today);
  const [formError, setFormError] = useState('');
  const [page, setPage] = useState(0);

  // the filter that is shown now, it changes when "Show" is clicked
  const [filter, setFilter] = useState({ type, action, userId, from, to });

  const { data, error, reload } = useLoad(async () => {
    const logs = await {
      recent: () => getRecentLogs(),
      all: () => getAllLogs(),
      action: () => getLogsByAction(filter.action),
      user: () => getLogsByUser(filter.userId),
      dates: () => getLogsBetween(filter.from, filter.to),
    }[filter.type]();
    return logs.sort((a, b) => b.timeStamp.localeCompare(a.timeStamp)); // newest first
  }, [filter]);

  function submit(event: FormEvent) {
    event.preventDefault();
    if (type === 'user' && !/^\d+$/.test(userId.trim())) return setFormError('Enter the ID of a user, it is a number');
    if (type === 'dates' && (!from || !to || to < from)) return setFormError('Choose a start date and a later end date');
    setFormError('');
    setPage(0);
    setFilter({ type, action, userId: userId.trim(), from, to });
  }

  return (
    <>
      <PageHeader title="Audit logs" text="Who did what, and when." />
      <section className="card">
        <form className="filters" onSubmit={submit} noValidate>
          <div className="field">
            <label htmlFor="log-type">Show</label>
            <select id="log-type" value={type} onChange={(event) => setType(event.target.value as FilterType)}>
              <option value="recent">Latest 10</option>
              <option value="all">All</option>
              <option value="action">By action</option>
              <option value="user">By user</option>
              <option value="dates">By date</option>
            </select>
          </div>
          {type === 'action' && (
            <div className="field">
              <label htmlFor="log-action">Action</label>
              <select id="log-action" value={action} onChange={(event) => setAction(event.target.value)}>
                {actions.map((value) => <option key={value} value={value}>{formatLabel(value)}</option>)}
              </select>
            </div>
          )}
          {type === 'user' && (
            <Field label="User ID" value={userId} inputMode="numeric" onChange={(event) => setUserId(event.target.value)} />
          )}
          {type === 'dates' && (
            <>
              <Field label="From" type="date" value={from} max={today} onChange={(event) => setFrom(event.target.value)} />
              <Field label="To" type="date" value={to} max={today} onChange={(event) => setTo(event.target.value)} />
            </>
          )}
          <button className="button">Show</button>
          {formError && <p className="field-error" role="alert">{formError}</p>}
        </form>

        {error && <ErrorMessage message={error} onRetry={reload} />}
        {!data && !error && <Loading />}
        {data?.length === 0 && !error && <Empty>No logs found.</Empty>}
        {data && data.length > 0 && !error && (
          <>
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr><th>Date</th><th>User</th><th>Action</th><th>Description</th></tr>
                </thead>
                <tbody>
                  {data.slice(page * PAGE_SIZE, (page + 1) * PAGE_SIZE).map((log) => (
                    <tr key={log.logId}>
                      <td>{formatDateTime(log.timeStamp)}</td>
                      <td>{log.username} <span className="muted">(ID {log.userId})</span></td>
                      <td>{formatLabel(log.action)}</td>
                      <td>{log.description}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <Pagination page={page} totalPages={Math.ceil(data.length / PAGE_SIZE)} onChange={setPage} />
          </>
        )}
      </section>
    </>
  );
}

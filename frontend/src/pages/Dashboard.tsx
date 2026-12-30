import { Link } from 'react-router-dom';
import { HandCoins, Send } from 'lucide-react';
import { getDashboard, getMyAccounts, getTransactions } from '../api/bankit';
import PageHeader from '../components/PageHeader';
import { Empty, ErrorMessage, Loading } from '../components/States';
import TransactionTable from '../components/TransactionTable';
import { useAuth } from '../context/AuthContext';
import { useNotifications } from '../context/NotificationContext';
import { useLoad } from '../hooks/useLoad';
import { formatMoney } from '../utils/format';

export default function Dashboard() {
  const { user } = useAuth();
  const { liveUpdates } = useNotifications();

  const { data, error, reload } = useLoad(async () => {
    const [summary, accounts, recent] = await Promise.all([
      getDashboard(),
      getMyAccounts(user!.userId),
      getTransactions(0, 5),
    ]);
    return { summary, account: accounts[0], recent: recent.transactions };
  }, [user!.userId, liveUpdates]);

  const header = <PageHeader title="Home" text={`Hello, ${user!.fullName}`} />;

  if (!data) return <>{header}{error ? <ErrorMessage message={error} onRetry={reload} /> : <Loading />}</>;

  const { summary, account, recent } = data;

  return (
    <>
      {header}

      {account?.status === 'FROZEN' && (
        <p className="notice" role="alert">Your account is frozen, so you cannot send money. Please contact the bank.</p>
      )}

      <section className="card balance">
        <div>
          <h2>Available balance</h2>
          <p className="balance-amount">{formatMoney(summary.totalBalance)}</p>
          {account && <p className="muted">Account number {account.accountNo}</p>}
        </div>
        <div className="buttons">
          <Link className="button" to="/send-money"><Send size={18} /> Send money</Link>
          <Link className="button secondary" to="/requests" state={{ tab: 'new' }}><HandCoins size={18} /> Request money</Link>
        </div>
      </section>

      <section className="stats" aria-label="This month">
        <div className="stat"><span className="muted">Sent this month</span><strong>{formatMoney(summary.moneySentThisMonth)}</strong></div>
        <div className="stat"><span className="muted">Received this month</span><strong>{formatMoney(summary.moneyReceivedThisMonth)}</strong></div>
        <div className="stat"><span className="muted">Transactions this month</span><strong>{summary.transactionsThisMonth}</strong></div>
        <div className="stat"><span className="muted">Beneficiaries</span><strong>{summary.beneficiaryCount}</strong></div>
      </section>

      <section className="card">
        <div className="card-head">
          <h2>Recent transactions</h2>
          <Link to="/transactions">View all</Link>
        </div>
        {recent.length === 0 ? <Empty>No transactions yet.</Empty> : <TransactionTable rows={recent} />}
      </section>
    </>
  );
}

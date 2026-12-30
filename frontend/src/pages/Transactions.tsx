import { useState } from 'react';
import { Link } from 'react-router-dom';
import { FileText } from 'lucide-react';
import { getTransactions } from '../api/bankit';
import PageHeader from '../components/PageHeader';
import Pagination from '../components/Pagination';
import { Empty, ErrorMessage, Loading } from '../components/States';
import TransactionTable from '../components/TransactionTable';
import { useNotifications } from '../context/NotificationContext';
import { useLoad } from '../hooks/useLoad';

export default function Transactions() {
  const [page, setPage] = useState(0);
  const { liveUpdates } = useNotifications();
  const { data, error, reload } = useLoad(() => getTransactions(page, 10), [page, liveUpdates]);

  return (
    <>
      <PageHeader title="Transactions" text="Everything that came in and went out.">
        <Link className="button secondary" to="/statements"><FileText size={18} /> Get statement</Link>
      </PageHeader>
      <section className="card">
        {error && <ErrorMessage message={error} onRetry={reload} />}
        {!data && !error && <Loading />}
        {data && !error && (data.totalRecords === 0
          ? <Empty>No transactions yet.</Empty>
          : <TransactionTable rows={data.transactions} />)}
        {data && <Pagination page={page} totalPages={data.totalPages} onChange={setPage} />}
      </section>
    </>
  );
}

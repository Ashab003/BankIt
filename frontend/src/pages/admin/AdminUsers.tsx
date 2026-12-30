import { useState } from 'react';
import { UserPlus } from 'lucide-react';
import { deleteUser, getAllUsers, registerAdmin } from '../../api/bankit';
import ConfirmDialog from '../../components/ConfirmDialog';
import Field from '../../components/Field';
import Modal from '../../components/Modal';
import PageHeader from '../../components/PageHeader';
import RegisterForm from '../../components/RegisterForm';
import { Empty, ErrorMessage, Loading } from '../../components/States';
import StatusBadge from '../../components/StatusBadge';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import { useLoad } from '../../hooks/useLoad';
import type { User } from '../../types';
import { formatDate, formatLabel } from '../../utils/format';

export default function AdminUsers() {
  const { user: me } = useAuth();
  const { data, error, reload } = useLoad(() => getAllUsers(), []);
  const [search, setSearch] = useState('');
  const [adding, setAdding] = useState(false);
  const [deleting, setDeleting] = useState<User | null>(null);
  const showToast = useToast();

  const text = search.trim().toLowerCase();
  const users = data?.filter((user) => `${user.fullName} ${user.username} ${user.email}`.toLowerCase().includes(text));

  return (
    <>
      <PageHeader title="Users" text="Everyone who is registered at BankIt.">
        <button className="button" onClick={() => setAdding(true)}><UserPlus size={18} /> Add admin</button>
      </PageHeader>
      <section className="card">
        <div className="filters">
          <Field label="Search by name, username or email" value={search} type="search"
            onChange={(event) => setSearch(event.target.value)} />
        </div>
        {error && <ErrorMessage message={error} onRetry={reload} />}
        {!data && !error && <Loading />}
        {users?.length === 0 && <Empty>No users found.</Empty>}
        {users && users.length > 0 && (
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th>ID</th><th>Name</th><th>Contact</th><th>Role</th><th>Status</th><th>Joined</th>
                  <th aria-label="Actions" />
                </tr>
              </thead>
              <tbody>
                {users.map((user) => (
                  <tr key={user.userId}>
                    <td>{user.userId}</td>
                    <td><strong>{user.fullName}</strong><br /><span className="muted">{user.username}</span></td>
                    <td>{user.email}<br /><span className="muted">{user.phoneNumber}</span></td>
                    <td>{user.roles.map(formatLabel).join(', ')}</td>
                    <td><StatusBadge status={user.status} /></td>
                    <td>{user.createdAt ? formatDate(user.createdAt) : '-'}</td>
                    <td className="right">
                      {user.status !== 'DELETED' && user.userId !== me!.userId && (
                        <button className="link-button danger" onClick={() => setDeleting(user)}>Delete</button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {adding && (
        <Modal title="Add admin" onClose={() => setAdding(false)}>
          <RegisterForm buttonLabel="Add admin" onRegister={async (admin) => {
            await registerAdmin(admin);
            showToast('success', `${admin.fullName} is now an admin.`);
            setAdding(false);
            reload();
          }} />
        </Modal>
      )}
      {deleting && (
        <ConfirmDialog
          title="Delete user"
          text={`${deleting.fullName} will not be able to log in any more. This cannot be undone here.`}
          confirmLabel="Delete user"
          danger
          onConfirm={async () => {
            await deleteUser(deleting.userId);
            showToast('success', `${deleting.fullName} was deleted.`);
            reload();
          }}
          onClose={() => setDeleting(null)}
        />
      )}
    </>
  );
}

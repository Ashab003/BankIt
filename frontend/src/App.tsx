import { Navigate, Outlet, Route, Routes } from 'react-router-dom';
import Layout from './components/Layout';
import { ErrorMessage, Loading } from './components/States';
import { useAuth } from './context/AuthContext';
import { NotificationProvider } from './context/NotificationContext';
import type { Role } from './types';
import Login from './pages/Login';
import SignUp from './pages/SignUp';
import ForgotPassword from './pages/ForgotPassword';
import Dashboard from './pages/Dashboard';
import SendMoney from './pages/SendMoney';
import Transactions from './pages/Transactions';
import Beneficiaries from './pages/Beneficiaries';
import Requests from './pages/Requests';
import Statements from './pages/Statements';
import Notifications from './pages/Notifications';
import Profile from './pages/Profile';
import Assistant from './pages/Assistant';
import NotFound from './pages/NotFound';
import AdminAccounts from './pages/admin/AdminAccounts';
import AdminUsers from './pages/admin/AdminUsers';
import FraudAlerts from './pages/admin/FraudAlerts';
import AuditLogs from './pages/admin/AuditLogs';

export default function App() {
  return (
    <Routes>
      <Route element={<GuestOnly />}>
        <Route path="/login" element={<Login />} />
        <Route path="/signup" element={<SignUp />} />
        <Route path="/forgot-password" element={<ForgotPassword />} />
      </Route>

      <Route element={<LoggedInOnly />}>
        <Route path="/" element={<Home />} />
        <Route path="/notifications" element={<Notifications />} />
        <Route path="/profile" element={<Profile />} />

        <Route element={<RoleOnly role="CUSTOMER" />}>
          <Route path="/send-money" element={<SendMoney />} />
          <Route path="/transactions" element={<Transactions />} />
          <Route path="/beneficiaries" element={<Beneficiaries />} />
          <Route path="/requests" element={<Requests />} />
          <Route path="/statements" element={<Statements />} />
          <Route path="/assistant" element={<Assistant />} />
        </Route>

        <Route element={<RoleOnly role="ADMIN" />}>
          <Route path="/admin/accounts" element={<AdminAccounts />} />
          <Route path="/admin/users" element={<AdminUsers />} />
          <Route path="/admin/fraud-alerts" element={<FraudAlerts />} />
          <Route path="/admin/audit-logs" element={<AuditLogs />} />
        </Route>

        <Route path="*" element={<NotFound />} />
      </Route>
    </Routes>
  );
}

// login pages: a user who is already logged in goes to the home page instead
function GuestOnly() {
  const { isLoggedIn } = useAuth();
  return isLoggedIn ? <Navigate to="/" replace /> : <Outlet />;
}

// every other page needs a login
function LoggedInOnly() {
  const { isLoggedIn, user, error, loadUser } = useAuth();

  if (!isLoggedIn) return <Navigate to="/login" replace />;
  if (error) return <div className="full-page"><ErrorMessage message={error} onRetry={loadUser} /></div>;
  if (!user) return <div className="full-page"><Loading /></div>;

  return (
    <NotificationProvider>
      <Layout />
    </NotificationProvider>
  );
}

// This only hides pages. The backend checks the role again on every request.
function RoleOnly({ role }: { role: Role }) {
  const { hasRole } = useAuth();
  return hasRole(role) ? <Outlet /> : <Navigate to="/" replace />;
}

// admins have no bank account, so they start on the accounts page
function Home() {
  const { hasRole } = useAuth();
  return hasRole('CUSTOMER') ? <Dashboard /> : <Navigate to="/admin/accounts" replace />;
}

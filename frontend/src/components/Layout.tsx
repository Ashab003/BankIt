import { useEffect, useState } from 'react';
import { Link, NavLink, Outlet, useLocation } from 'react-router-dom';
import {
  ArrowLeftRight,
  Bell,
  FileText,
  HandCoins,
  House,
  LogOut,
  Menu,
  MessageCircle,
  ScrollText,
  Send,
  ShieldAlert,
  UserRound,
  Users,
  WalletCards,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useNotifications } from '../context/NotificationContext';
import ConfirmDialog from './ConfirmDialog';
import Logo from './Logo';

const customerLinks = [
  { to: '/', label: 'Home', icon: House },
  { to: '/send-money', label: 'Send money', icon: Send },
  { to: '/requests', label: 'Payment requests', icon: HandCoins },
  { to: '/beneficiaries', label: 'Beneficiaries', icon: Users },
  { to: '/transactions', label: 'Transactions', icon: ArrowLeftRight },
  { to: '/statements', label: 'Statements', icon: FileText },
  { to: '/assistant', label: 'Assistant', icon: MessageCircle },
];

const adminLinks = [
  { to: '/admin/accounts', label: 'Accounts', icon: WalletCards },
  { to: '/admin/users', label: 'Users', icon: Users },
  { to: '/admin/fraud-alerts', label: 'Fraud alerts', icon: ShieldAlert },
  { to: '/admin/audit-logs', label: 'Audit logs', icon: ScrollText },
];

// the blue menu on the left and the bar on top, the page itself goes into <Outlet />
export default function Layout() {
  const { user, hasRole, logout } = useAuth();
  const { unreadCount } = useNotifications();
  const { pathname } = useLocation();
  const [menuOpen, setMenuOpen] = useState(false); // only used on small screens
  const [askLogout, setAskLogout] = useState(false);

  const links = [...(hasRole('CUSTOMER') ? customerLinks : []), ...(hasRole('ADMIN') ? adminLinks : [])];

  useEffect(() => {
    setMenuOpen(false);
    window.scrollTo(0, 0);
  }, [pathname]);

  return (
    <div className="layout">
      <aside className={menuOpen ? 'sidebar open' : 'sidebar'}>
        <Link to="/" className="logo-link">
          <Logo />
        </Link>

        <nav aria-label="Main">
          {links.map(({ to, label, icon: Icon }) => (
            <NavLink key={to} to={to} end>
              <Icon size={20} />
              {label}
            </NavLink>
          ))}
        </nav>

        <button className="logout" onClick={() => setAskLogout(true)}>
          <LogOut size={20} />
          Log out
        </button>
      </aside>

      {menuOpen && <div className="sidebar-shade" onClick={() => setMenuOpen(false)} />}

      <div className="content">
        <header className="topbar">
          <button className="icon-button menu-button" onClick={() => setMenuOpen(true)} aria-label="Open menu">
            <Menu size={24} />
          </button>

          <Link
            to="/notifications"
            className="icon-button bell"
            aria-label={`Notifications, ${unreadCount} unread`}
          >
            <Bell size={22} />
            {unreadCount > 0 && <span className="count">{unreadCount > 99 ? '99+' : unreadCount}</span>}
          </Link>

          <Link to="/profile" className="profile-link">
            <UserRound size={20} />
            <span>{user?.fullName}</span>
          </Link>
        </header>

        <main>
          <Outlet />
        </main>
      </div>

      {askLogout && (
        <ConfirmDialog
          title="Log out"
          text="Are you sure you want to log out?"
          confirmLabel="Log out"
          onConfirm={logout}
          onClose={() => setAskLogout(false)}
        />
      )}
    </div>
  );
}

import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';
import * as bankit from '../api/bankit';
import { clearToken, getToken, saveToken, setSessionEndedHandler } from '../api/client';
import type { Role, User } from '../types';
import { useToast } from './ToastContext';

interface Auth {
  isLoggedIn: boolean;
  user: User | null; // null while it is still loading
  error: string;
  login: (usernameOrEmail: string, password: string) => Promise<void>;
  logout: () => Promise<void>;
  endSession: () => void;
  loadUser: () => Promise<void>;
  setUser: (user: User) => void;
  hasRole: (role: Role) => boolean;
}

const AuthContext = createContext<Auth | null>(null);

// knows who is logged in, every page can ask with useAuth()
export function AuthProvider({ children }: { children: ReactNode }) {
  const [isLoggedIn, setIsLoggedIn] = useState(getToken() !== null);
  const [user, setUser] = useState<User | null>(null);
  const [error, setError] = useState('');
  const showToast = useToast();

  const endSession = useCallback(() => {
    clearToken();
    setIsLoggedIn(false);
    setUser(null);
    setError('');
  }, []);

  const loadUser = useCallback(async () => {
    setError('');
    const token = getToken();
    try {
      const profile = await bankit.getMyProfile();
      if (token === getToken()) setUser(profile);
    } catch (problem) {
      if (token === getToken()) setError((problem as Error).message);
    }
  }, []);

  useEffect(() => {
    setSessionEndedHandler(() => {
      endSession();
      showToast('error', 'Your session has ended. Please log in again.');
    });
  }, [endSession, showToast]);

  // after a login, and after a page refresh when there is still a token
  useEffect(() => {
    if (isLoggedIn) loadUser();
  }, [isLoggedIn, loadUser]);

  async function login(usernameOrEmail: string, password: string) {
    const { token } = await bankit.login(usernameOrEmail, password);
    saveToken(token);
    setIsLoggedIn(true);
  }

  async function logout() {
    try {
      await bankit.logout();
    } catch {
      // the user wants to leave, so we log out here even if the server does not answer
    }
    endSession();
  }

  const hasRole = (role: Role) => user?.roles.includes(role) ?? false;

  return (
    <AuthContext.Provider value={{ isLoggedIn, user, error, login, logout, endSession, loadUser, setUser, hasRole }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const auth = useContext(AuthContext);
  if (!auth) throw new Error('useAuth must be used inside AuthProvider');
  return auth;
}

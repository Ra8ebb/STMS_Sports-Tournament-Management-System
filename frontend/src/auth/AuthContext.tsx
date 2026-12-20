import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { api, onUnauthorized, tokenStore } from '../api/client';
import type { AuthResponse, UserView } from '../api/types';

interface AuthState {
  user: UserView | null;
  ready: boolean;
  login: (email: string, password: string) => Promise<UserView>;
  register: (fullName: string, email: string, password: string) => Promise<UserView>;
  logout: () => void;
  refresh: () => Promise<void>;
  can: (permission: string) => boolean;
  hasRole: (role: string) => boolean;
}

const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserView | null>(null);
  const [ready, setReady] = useState(false);

  const refresh = useCallback(async () => {
    if (!tokenStore.get()) {
      setUser(null);
      return;
    }
    try {
      setUser(await api.get<UserView>('/api/account/me'));
    } catch {
      tokenStore.clear();
      setUser(null);
    }
  }, []);

  useEffect(() => {
    onUnauthorized(() => setUser(null));
    refresh().finally(() => setReady(true));
  }, [refresh]);

  const accept = (res: AuthResponse) => {
    tokenStore.set(res.token);
    setUser(res.user);
    return res.user;
  };

  const value = useMemo<AuthState>(() => ({
    user,
    ready,
    login: async (email, password) => accept(await api.post<AuthResponse>('/api/auth/login', { email, password })),
    register: async (fullName, email, password) =>
      accept(await api.post<AuthResponse>('/api/auth/register', { fullName, email, password })),
    logout: () => {
      tokenStore.clear();
      setUser(null);
    },
    refresh,
    can: (permission) => !!user?.permissions.includes(permission),
    hasRole: (role) => !!user?.roles.includes(role),
  }), [user, ready, refresh]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

// eslint-disable-next-line react-refresh/only-export-components
export function useAuth(): AuthState {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}

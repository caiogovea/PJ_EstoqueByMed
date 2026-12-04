import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import { authApi, setUnauthorizedHandler } from '../services/api';
import type { AuthUser } from '../types';

interface AuthValue { user: AuthUser | null; loading: boolean; signIn: (email: string, senha: string) => Promise<AuthUser>; signOut: () => Promise<void>; refresh: () => Promise<void> }
const AuthContext = createContext<AuthValue | null>(null);
export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<AuthUser | null>(null);
  const [loading, setLoading] = useState(true);
  const refresh = useCallback(async () => {
    try { const { data } = await authApi.me(); setUser(data as AuthUser); }
    catch { setUser(null); }
    finally { setLoading(false); }
  }, []);
  useEffect(() => { setUnauthorizedHandler(() => { setUser(null); if (window.location.pathname !== '/login') window.location.assign('/login'); }); void refresh(); }, [refresh]);
  const signIn = useCallback(async (email: string, senha: string) => {
    const { data } = await authApi.login(email, senha);
    const account = data as AuthUser;
    setUser(account);
    return account;
  }, []);
  const signOut = useCallback(async () => {
    try { await authApi.logout(); } finally { setUser(null); window.location.assign('/login'); }
  }, []);
  const value = useMemo(() => ({ user, loading, signIn, signOut, refresh }), [user, loading, signIn, signOut, refresh]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
export function useAuth() { const value = useContext(AuthContext); if (!value) throw new Error('useAuth deve ser usado dentro de AuthProvider.'); return value; }

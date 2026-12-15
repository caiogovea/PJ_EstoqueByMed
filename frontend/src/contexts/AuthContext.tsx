/**
 * Mantém a sessão do usuário e oferece operações de login, logout e atualização para a árvore React.
 */
import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import { authApi, setUnauthorizedHandler } from '../services/api';
import type { AuthUser } from '../types';

/**
 * Define os dados da sessão e as operações compartilhadas de autenticação.
 */
interface AuthValue { user: AuthUser | null; loading: boolean; signIn: (email: string, senha: string) => Promise<AuthUser>; signOut: () => Promise<void>; refresh: () => Promise<void> }
/**
 * Armazena o estado de autenticação acessível pelos componentes React.
 */
const AuthContext = createContext<AuthValue | null>(null);
/**
 * Carrega e fornece a sessão atual, login, logout e atualização da conta.
 */
export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<AuthUser | null>(null);
  const [loading, setLoading] = useState(true);
  /** Revalida a sessão persistida no backend e atualiza o estado de carregamento. */
  const refresh = useCallback(async () => {
    try { const { data } = await authApi.me(); setUser(data as AuthUser); }
    catch { setUser(null); }
    finally { setLoading(false); }
  }, []);
  useEffect(() => { setUnauthorizedHandler(() => { setUser(null); if (window.location.pathname !== '/login') window.location.assign('/login'); }); void refresh(); }, [refresh]);
  /** Autentica a conta e disponibiliza seus dados para as rotas protegidas. */
  const signIn = useCallback(async (email: string, senha: string) => {
    const { data } = await authApi.login(email, senha);
    const account = data as AuthUser;
    setUser(account);
    return account;
  }, []);
  /** Encerra a sessão no backend e redireciona para a tela de login. */
  const signOut = useCallback(async () => {
    try { await authApi.logout(); } finally { setUser(null); window.location.assign('/login'); }
  }, []);
  const value = useMemo(() => ({ user, loading, signIn, signOut, refresh }), [user, loading, signIn, signOut, refresh]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
/**
 * Lê o contexto de autenticação e sinaliza uso fora do provedor.
 */
export function useAuth() { const value = useContext(AuthContext); if (!value) throw new Error('useAuth deve ser usado dentro de AuthProvider.'); return value; }

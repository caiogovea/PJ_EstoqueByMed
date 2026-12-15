/**
 * Processa a autenticação local e direciona a pessoa para a rota adequada ao seu perfil.
 */
import { useState } from 'react';
import type { FormEvent } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { LockKeyhole, ArrowRight, ShieldCheck } from 'lucide-react';
import { useAuth } from '../contexts/AuthContext';
import { useToast } from '../contexts/ToastContext';
import { Button, Field, Input } from '../components/ui';

/**
 * Valida as credenciais, apresenta erros de autenticação e redireciona após o login.
 */
export function LoginPage() {
  const { user, loading, signIn } = useAuth();
  const { notify } = useToast();
  const navigate = useNavigate();
  const location = useLocation();
  const [email, setEmail] = useState('');
  const [senha, setSenha] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  if (!loading && user) return <Navigate to={user.role === 'operacional' ? '/estoque' : '/dashboard-estoque'} replace/>;
  /**
   * Envia as credenciais, informa falhas e navega após autenticação.
   */
  const submit = async (event: FormEvent) => {
    event.preventDefault(); setBusy(true); setError('');
    try {
      const account = await signIn(email.trim(), senha);
      notify(`Bem-vindo, ${account.nome.split(' ')[0]}.`, 'success');
      const requested = (location.state as { from?: string } | null)?.from;
      navigate(requested && requested !== '/login' ? requested : account.role === 'operacional' ? '/estoque' : '/dashboard-estoque', { replace: true });
    } catch (e) {
      const message = e instanceof Error ? e.message : 'Não foi possível entrar.';
      const status = (e as { status?: number }).status;
      setError(status === 429 ? 'Muitas tentativas de acesso. Aguarde alguns minutos antes de tentar novamente.' : message);
    } finally { setBusy(false); }
  };
  return <div className="login-screen">
    <section className="login-visual"><div className="brand"><img src="/brand/bymed-logo-lockup-transparent.png" alt="byMED"/><small>LOGÍSTICA</small></div><div className="login-copy"><div className="login-badge"><ShieldCheck size={15}/> OPERAÇÃO • ESTOQUE • CONTROLE</div><h1>Logística sob<br/><span style={{color:'var(--accent)'}}>controle.</span></h1><p>Uma visão integrada da operação logística byMED. Acompanhe níveis de estoque, movimentações, indicadores e ocorrências em um só ambiente.</p></div><div className="login-footer">BYMED LOGÍSTICA / PORTAL INTERNO</div></section>
    <section className="login-form-side"><form className="login-card" onSubmit={submit}><div className="brand"><img src="/brand/bymed-logo-login.png" alt="byMED"/><small>LOGÍSTICA</small></div><h2>Acesse sua conta</h2><p>Entre com seu e-mail corporativo e senha.</p>
      <div className="login-fields">{error && <div className="login-error">{error}</div>}<Field label="E-MAIL"><Input type="email" autoComplete="username" placeholder="nome@medgrupo.com.br" value={email} onChange={(e) => setEmail(e.target.value)} required/></Field><Field label="SENHA"><Input type="password" autoComplete="current-password" placeholder="Sua senha" value={senha} onChange={(e) => setSenha(e.target.value)} required/></Field><Button type="submit" loading={busy} className="w-full" style={{width:'100%',height:43}}><LockKeyhole size={16}/> Entrar no sistema <ArrowRight size={16}/></Button></div>
      <div className="login-footer" style={{marginTop:28}}>SESSÃO PROTEGIDA • ACESSO POR PERFIL</div>
    </form></section>
  </div>;
}

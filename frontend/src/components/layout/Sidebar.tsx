/**
 * Renderiza a navegação principal e as ações da sessão, adaptadas ao perfil e à tela.
 */
import { useState } from 'react';
import { NavLink } from 'react-router-dom';
import { ArrowLeftFromLine, ArrowRightFromLine, BookOpen, BarChart3, ClipboardList, FileClock, LayoutDashboard, Menu, X, Users, Warehouse, AlertTriangle } from 'lucide-react';
import { useAuth } from '../../contexts/AuthContext';
import { canDashboard, canManageStock, canUsers } from '../../utils/permissions';

/**
 * Define os destinos de navegação e os perfis que podem visualizá-los.
 */
const nav = [
  { label: 'Dashboard Estoque', to: '/dashboard-estoque', icon: LayoutDashboard, allow: (r: any) => canDashboard(r) },
  { label: 'Dashboard Geral', to: '/dashboard-geral', icon: BarChart3, allow: (r: any) => canDashboard(r) },
  { label: 'Estoque byMED', to: '/estoque', icon: Warehouse, allow: () => true },
  { label: 'Registro de movimentação', to: '/registro', icon: ClipboardList, allow: () => true },
  { label: 'Movimentações', to: '/movimentacoes', icon: FileClock, allow: () => true },
  { label: 'Ocorrências', to: '/ocorrencias', icon: AlertTriangle, allow: () => true },
  { label: 'Usuários e auditoria', to: '/usuarios', icon: Users, allow: (r: any) => canUsers(r) },
  { label: 'Guia de uso', to: '/guia', icon: BookOpen, allow: () => true },
];
/**
 * Renderiza navegação responsiva, identidade do usuário e encerramento de sessão.
 */
export function Sidebar() {
  const { user, signOut } = useAuth();
  const [collapsed, setCollapsed] = useState(false);
  const [mobileOpen, setMobileOpen] = useState(false);
  if (!user) return null;
  return <>
    <button className="mobile-menu-toggle" onClick={() => setMobileOpen(true)} aria-label="Abrir navegação" aria-expanded={mobileOpen} aria-controls="sidebar-navigation"><Menu size={20}/></button>
    {mobileOpen && <button className="mobile-nav-backdrop" aria-label="Fechar navegação" onClick={() => setMobileOpen(false)}/>}
    <aside id="sidebar-navigation" className={`sidebar ${collapsed ? 'sidebar-collapsed' : ''} ${mobileOpen ? 'sidebar-mobile-open' : ''}`}>
    <div className="brand-row"><a className="brand" href="/dashboard-estoque" aria-label="byMED Logística"><img src="/brand/bymed-logo-lockup.png" alt="byMED"/><small>LOGÍSTICA</small></a><button className="collapse-btn desktop-collapse" onClick={() => setCollapsed(!collapsed)} aria-label={collapsed ? 'Expandir menu' : 'Recolher menu'} title={collapsed ? 'Expandir menu' : 'Recolher menu'}>{collapsed ? <ArrowRightFromLine size={18}/> : <ArrowLeftFromLine size={18}/>}</button><button className="collapse-btn mobile-nav-close" onClick={() => setMobileOpen(false)} aria-label="Fechar navegação"><X size={18}/></button></div>
    <div className="user-card"><div className="avatar">{user.foto_url ? <img src={user.foto_url} alt="Foto do usuário"/> : user.iniciais}</div><div className="user-meta"><strong>{user.nome}</strong><small>{user.role}</small></div></div>
    <div className="nav-caption">MÓDULOS</div>
    <nav id="primary-navigation" className="main-nav" aria-label="Navegação principal">{nav.filter((item) => item.allow(user.role)).map(({ label, to, icon: Icon }) => <NavLink key={to} to={to} onClick={() => setMobileOpen(false)} className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`} aria-label={label} title={label}><Icon size={18}/><span>{label}</span></NavLink>)}</nav>
    <div className="sidebar-bottom"><div className="environment"><span className="live-dot"/> API / SESSÃO</div><button className="logout-btn" onClick={() => void signOut()}><ArrowLeftFromLine size={17}/><span>Sair do sistema</span></button></div>
    </aside>
  </>;
}

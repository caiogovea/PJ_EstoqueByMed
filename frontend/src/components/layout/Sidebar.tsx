import { useState } from 'react';
import { NavLink } from 'react-router-dom';
import { Activity, ArrowLeftFromLine, ArrowRightFromLine, BookOpen, Boxes, BarChart3, ClipboardList, FileClock, FileSpreadsheet, LayoutDashboard, Package, PackageSearch, Settings2, ShieldCheck, Truck, Users, Warehouse, AlertTriangle } from 'lucide-react';
import { useAuth } from '../../contexts/AuthContext';
import { canDashboard, canManageStock, canUsers } from '../../utils/permissions';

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
export function Sidebar() {
  const { user, signOut } = useAuth();
  const [collapsed, setCollapsed] = useState(false);
  if (!user) return null;
  return <aside className={`sidebar ${collapsed ? 'sidebar-collapsed' : ''}`}>
    <div className="brand-row"><div className="brand"><strong><span>by</span><b>MED</b></strong><small>LOGÍSTICA</small></div><button className="collapse-btn" onClick={() => setCollapsed(!collapsed)} title={collapsed ? 'Expandir menu' : 'Recolher menu'}>{collapsed ? <ArrowRightFromLine size={18}/> : <ArrowLeftFromLine size={18}/>}</button></div>
    <div className="user-card"><div className="avatar">{user.foto_url ? <img src={user.foto_url} alt="Foto do usuário"/> : user.iniciais}</div><div className="user-meta"><strong>{user.nome}</strong><small>{user.role}</small></div></div>
    <div className="nav-caption">MÓDULOS</div>
    <nav className="main-nav">{nav.filter((item) => item.allow(user.role)).map(({ label, to, icon: Icon }) => <NavLink key={to} to={to} className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`} title={collapsed ? label : undefined}><Icon size={18}/><span>{label}</span></NavLink>)}</nav>
    <div className="sidebar-bottom"><div className="environment"><span className="live-dot"/> API / SESSÃO</div><button className="logout-btn" onClick={() => void signOut()}><ArrowLeftFromLine size={17}/><span>Sair do sistema</span></button></div>
  </aside>;
}

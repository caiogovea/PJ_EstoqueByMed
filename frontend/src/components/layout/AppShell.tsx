/**
 * Monta a estrutura compartilhada das páginas autenticadas, com navegação e conteúdo da rota.
 */
import { Outlet } from 'react-router-dom';
import { Sidebar } from './Sidebar';
import { AssistantDrawer } from '../assistant/AssistantDrawer';
/**
 * Compõe menu lateral, conteúdo da rota atual e assistente global.
 */
export function AppShell() { return <div className="app-shell"><Sidebar/><main className="main-content"><Outlet/></main><AssistantDrawer/></div>; }

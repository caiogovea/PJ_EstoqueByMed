import { Outlet } from 'react-router-dom';
import { Sidebar } from './Sidebar';
import { AssistantDrawer } from '../assistant/AssistantDrawer';
export function AppShell() { return <div className="app-shell"><Sidebar/><main className="main-content"><Outlet/></main><AssistantDrawer/></div>; }

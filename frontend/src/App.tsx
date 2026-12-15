/**
 * Define as rotas da aplicação e os redirecionamentos iniciais conforme a sessão e o perfil do usuário.
 */
import { Navigate, Route, Routes } from 'react-router-dom';
import { ProtectedRoute } from './components/layout/ProtectedRoute';
import { AppShell } from './components/layout/AppShell';
import { useAuth } from './contexts/AuthContext';
import { LoadingState } from './components/ui';
import { LoginPage } from './pages/LoginPage';
import { StockDashboardPage } from './pages/StockDashboardPage';
import { StockManagementPage } from './pages/StockManagementPage';
import { GeneralDashboardPage } from './pages/GeneralDashboardPage';
import { MovementRegistryPage } from './pages/MovementRegistryPage';
import { MovementsHistoryPage } from './pages/MovementsHistoryPage';
import { OccurrencesPage } from './pages/OccurrencesPage';
import { UsersPage } from './pages/UsersPage';
import { GuidePage } from './pages/GuidePage';

/**
 * Escolhe a primeira rota para uma pessoa autenticada e envia sessões ausentes ao login.
 */
function StartRedirect() {
  const { user, loading } = useAuth();
  if (loading) return <LoadingState label="Abrindo byMED Logística..."/>;
  if (!user) return <Navigate to="/login" replace/>;
  return <Navigate to={user.role === 'operacional' ? '/estoque' : '/dashboard-estoque'} replace/>;
}
/**
 * Declara o mapa de rotas públicas e protegidas da aplicação.
 */
export default function App() {
  return <Routes>
    <Route path="/login" element={<LoginPage/>}/>
    <Route element={<ProtectedRoute/>}>
      <Route element={<AppShell/>}>
        <Route index element={<StartRedirect/>}/>
        <Route element={<ProtectedRoute roles={['administrador','administrativo','gestor']}/> }>
          <Route path="dashboard-estoque" element={<StockDashboardPage/>}/>
          <Route path="dashboard-geral" element={<GeneralDashboardPage/>}/>
        </Route>
        <Route path="estoque" element={<StockManagementPage/>}/>
        <Route path="registro" element={<MovementRegistryPage/>}/>
        <Route path="movimentacoes" element={<MovementsHistoryPage/>}/>
        <Route path="ocorrencias" element={<OccurrencesPage/>}/>
        <Route element={<ProtectedRoute roles={['administrador']}/> }><Route path="usuarios" element={<UsersPage/>}/></Route>
        <Route path="guia" element={<GuidePage/>}/>
      </Route>
    </Route>
    <Route path="*" element={<StartRedirect/>}/>
  </Routes>;
}

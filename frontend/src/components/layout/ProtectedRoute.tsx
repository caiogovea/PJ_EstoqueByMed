/**
 * Controla o acesso às rotas pela sessão autenticada e pelos perfis permitidos.
 */
import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from '../../contexts/AuthContext';
import type { Role } from '../../types';
import { LoadingState } from '../ui';

/**
 * Exige sessão válida e, quando informados, um dos perfis autorizados.
 */
export function ProtectedRoute({ roles }: { roles?: Role[] }) {
  const { user, loading } = useAuth();
  const location = useLocation();
  if (loading) return <LoadingState label="Verificando sessão..."/>;
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname }}/>;
  if (roles && !roles.includes(user.role)) return <Navigate to={user.role === 'operacional' ? '/estoque' : '/dashboard-estoque'} replace/>;
  return <Outlet/>;
}

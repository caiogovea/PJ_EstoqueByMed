/**
 * Centraliza as regras de apresentação de recursos conforme o perfil autenticado.
 */
import type { Role } from '../types';
/**
 * Indica se o perfil pode administrar cadastros e saldos de estoque.
 */
export const canManageStock = (role?: Role) => role === 'administrador' || role === 'administrativo';
/**
 * Indica se o perfil pode acessar os dashboards.
 */
export const canDashboard = (role?: Role) => role !== 'operacional' && Boolean(role);
/**
 * Indica se o perfil pertence à operação autorizada a registrar movimentos.
 */
export const canOperate = (role?: Role) => role === 'administrador' || role === 'administrativo' || role === 'operacional';
/**
 * Indica se o perfil pode criar registros operacionais.
 */
export const canWriteOperations = (role?: Role) => role !== 'gestor' && Boolean(role);
/**
 * Indica se o perfil pode solicitar ou executar estornos na interface.
 */
export const canReverse = (role?: Role) => canManageStock(role);
/**
 * Indica se o perfil pode administrar ocorrências.
 */
export const canManageOccurrences = (role?: Role) => canManageStock(role);
/**
 * Restringe a gestão de contas ao perfil administrador.
 */
export const canUsers = (role?: Role) => role === 'administrador';

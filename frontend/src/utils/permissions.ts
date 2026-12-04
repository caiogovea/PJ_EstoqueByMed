import type { Role } from '../types';
export const canManageStock = (role?: Role) => role === 'administrador' || role === 'administrativo';
export const canDashboard = (role?: Role) => role !== 'operacional' && Boolean(role);
export const canOperate = (role?: Role) => role === 'administrador' || role === 'administrativo' || role === 'operacional';
export const canWriteOperations = (role?: Role) => role !== 'gestor' && Boolean(role);
export const canReverse = (role?: Role) => canManageStock(role);
export const canManageOccurrences = (role?: Role) => canManageStock(role);
export const canUsers = (role?: Role) => role === 'administrador';

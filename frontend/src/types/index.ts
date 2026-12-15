/**
 * Declara os contratos TypeScript compartilhados entre telas, autenticação e respostas da API.
 */
export type Role = 'administrador' | 'administrativo' | 'operacional' | 'gestor';
/**
 * Dados da conta autenticada retornados pelo backend.
 */
export interface AuthUser { id: number; nome: string; iniciais: string; role: Role; email: string; foto_url?: string | null; ativo: boolean }
/**
 * Formato de categoria de estoque consumido pelas telas.
 */
export interface Category { id: number; nome: string; digitos: string; cor: string; created_at?: string; created_by?: string; ativo: boolean }
/**
 * Formato do cadastro de item e dos saldos de estoque.
 */
export interface Item { id: number; nome: string; categoriaId: number; categoriaNome: string; codigoInterno: string; valorComercial?: number; imagemUrl?: string; estoqueMinimo: number; entradas: number; saidas: number; quantidadeEstoque: number; quantidadeDefeito: number; quantidadeReservada: number; estoqueDisponivel: number; especificacao: 'produto' | 'montagem'; custoMontagem?: number; limiteCriticoPct?: number; limiteBomPct?: number; ultimaMovimentacao?: string; ativo: boolean }
/**
 * Formato do produto comercial e seus vínculos com o estoque.
 */
export interface Product { id: number; nome: string; imagemUrl?: string; composto: boolean; componentesJson?: Array<{codigo:string;qtd:number}> | null; montagemJson?: Array<{codigo:string;qtd:number}> | null; skuEcommerce?: string; codigoEstoque?: string; ativo: boolean }
/**
 * Formato de ocorrência logística usado em consulta e edição.
 */
export interface Occurrence { id: number; linkTicket?: string; pedidoNumero: string; produto: string; tipo: string; descricao?: string; precisaDevolucao: boolean; rastreioDevolucao?: string; custoDevolucao?: number; codigoReenvio?: string; custoReenvio?: number; status: string; slaDias?: number; createdAt?: string }
/**
 * Estrutura de resultado paginado retornada pela API.
 */
export interface PageResult<T> { content: T[]; totalPages: number; totalElements: number; number: number; size: number }
/**
 * Campos de erro que podem acompanhar uma resposta não bem-sucedida.
 */
export interface ApiErrorBody { success?: boolean; error?: string; message?: string }

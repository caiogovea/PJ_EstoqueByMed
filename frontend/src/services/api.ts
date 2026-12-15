/**
 * Configura o cliente HTTP, a proteção CSRF, o tratamento de sessão expirada e os endpoints REST.
 */
import axios, { AxiosError, type InternalAxiosRequestConfig } from 'axios';
import type { ApiErrorBody } from '../types';

/**
 * Permite configurar uma URL absoluta; vazio utiliza o proxy da mesma origem.
 */
const baseURL = import.meta.env.VITE_API_URL || '';

/**
 * Cliente Axios com cookies de sessão e conteúdo JSON por padrão.
 */
export const api = axios.create({
  baseURL,
  withCredentials: true,
  headers: {
    'Content-Type': 'application/json',
  },
});

let csrfToken: string | null = null;
let csrfPromise: Promise<string> | null = null;
let unauthorizedHandler: (() => void) | null = null;

/**
 * Registra a ação global a executar quando a API responder sessão expirada.
 */
export function setUnauthorizedHandler(handler: () => void) {
  unauthorizedHandler = handler;
}

/**
 * Obtém e reutiliza o token CSRF antes de chamadas que alteram dados.
 */
export async function ensureCsrf(force = false): Promise<string> {
  if (!force && csrfToken) {
    return csrfToken;
  }

  if (!csrfPromise) {
    csrfPromise = api
      .get<{ token: string }>('/api/v1/auth/csrf')
      .then(({ data }) => {
        csrfToken = data.token;
        return data.token;
      })
      .finally(() => {
        csrfPromise = null;
      });
  }

  return csrfPromise;
}

/** Acrescenta o token CSRF às requisições que alteram dados. */
api.interceptors.request.use(async (config: InternalAxiosRequestConfig) => {
  const method = (config.method || 'get').toLowerCase();

  if (['post', 'put', 'patch', 'delete'].includes(method)) {
    const token = csrfToken || await ensureCsrf();
    config.headers.set('X-XSRF-TOKEN', token);
  }

  return config;
});

/** Normaliza erros da API e aciona a limpeza global quando a sessão expira. */
api.interceptors.response.use(
  (response) => response,
  (error: AxiosError<ApiErrorBody>) => {
    const status = error.response?.status;
    const requestUrl = String(error.config?.url || '');

    if (
      status === 401 &&
      !requestUrl.includes('/auth/login') &&
      !requestUrl.includes('/auth/csrf')
    ) {
      unauthorizedHandler?.();
    }

    const message =
      error.response?.data?.error ||
      error.response?.data?.message ||
      error.message ||
      'Falha ao comunicar com a API.';

    return Promise.reject(
      Object.assign(new Error(message), {
        status,
        payload: error.response?.data,
      }),
    );
  },
);

/**
 * Agrupa as chamadas de consulta de sessão, login e logout.
 */
export const authApi = {
  me: () => api.get('/api/v1/auth/me'),

  login: async (email: string, senha: string) => {
    await ensureCsrf(true);
    return api.post('/api/v1/auth/login', { email, senha });
  },

  logout: async () => {
    await ensureCsrf();
    return api.post('/api/v1/auth/logout');
  },
};

/**
 * Centraliza os caminhos REST usados pelas telas.
 */
export const endpoints = {
  categories: '/api/v1/categories',
  items: '/api/v1/items',
  products: '/api/v1/products',
  stockDashboard: '/api/v1/dashboard/stock',
  generalDashboard: '/api/v1/dashboard/general',
  sales: '/api/v1/sales',
  transfers: '/api/v1/transfers',
  reshipments: '/api/v1/reshipments',
  movements: '/api/v1/movements',
  inventories: '/api/v1/inventories',
  occurrences: '/api/v1/occurrences',
  rules: '/api/v1/rules',
  nfEntries: '/api/v1/nf-entries',
  users: '/api/v1/users',
  audit: '/api/v1/audit-logs',
};

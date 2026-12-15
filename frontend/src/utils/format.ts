/**
 * Centraliza formatação de moeda, números, datas, rótulos, status e mensagens de erro.
 */
export const brl = (value?: number | string | null) => new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' }).format(Number(value || 0));
/**
 * Formata um número com o limite de casas decimais solicitado.
 */
export const number = (value?: number | string | null, digits = 0) => new Intl.NumberFormat('pt-BR', { maximumFractionDigits: digits }).format(Number(value || 0));
/**
 * Formata data e hora no padrão local brasileiro.
 */
export const dateTime = (value?: string | null) => value ? new Intl.DateTimeFormat('pt-BR', { dateStyle: 'short', timeStyle: 'short' }).format(new Date(value)) : '—';
/**
 * Formata uma data sem deslocamento de dia por fuso horário.
 */
export const dateOnly = (value?: string | null) => value ? new Intl.DateTimeFormat('pt-BR').format(new Date(`${value.slice(0,10)}T12:00:00`)) : '—';
/**
 * Retorna a data local atual no formato ISO de calendário.
 */
export const today = () => new Date().toLocaleDateString('en-CA');
/**
 * Retorna o primeiro dia do ano corrente no formato ISO.
 */
export const yearStart = () => `${new Date().getFullYear()}-01-01`;
/**
 * Extrai as iniciais dos dois primeiros nomes.
 */
export const initials = (name = '') => name.split(/\s+/).filter(Boolean).slice(0,2).map((part) => part[0]).join('').toUpperCase();
/**
 * Associa termos de status às cores semânticas da interface.
 */
export const statusTone = (status = '') => {
  const value = status.toLowerCase();
  if (/aprov|bom|entrada|conclu|adequada|ativo/.test(value)) return 'success';
  if (/pend|normal|baixo|reserv|estorno|andamento|b/.test(value)) return 'warning';
  if (/rejeit|cr[ií]tico|risco|sa[ií]da|cancel|inativo|aberta/.test(value)) return 'danger';
  return 'muted';
};
/**
 * Converte identificadores técnicos em rótulos legíveis em português.
 */
export function humanize(value?: string) {
  return (value || '—')
    .replace(/_/g, ' ')
    .toLocaleLowerCase('pt-BR')
    .replace(/(^|[^\p{L}\p{N}])(\p{L})/gu, (_, separator, letter) =>
      separator + letter.toLocaleUpperCase('pt-BR')
    );
}
/**
 * Extrai uma mensagem segura de um erro desconhecido.
 */
export function errorMessage(error: unknown) { return error instanceof Error ? error.message : 'Ocorreu um erro inesperado.'; }

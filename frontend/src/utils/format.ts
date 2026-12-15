export const brl = (value?: number | string | null) => new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' }).format(Number(value || 0));
export const number = (value?: number | string | null, digits = 0) => new Intl.NumberFormat('pt-BR', { maximumFractionDigits: digits }).format(Number(value || 0));
export const dateTime = (value?: string | null) => value ? new Intl.DateTimeFormat('pt-BR', { dateStyle: 'short', timeStyle: 'short' }).format(new Date(value)) : '—';
export const dateOnly = (value?: string | null) => value ? new Intl.DateTimeFormat('pt-BR').format(new Date(`${value.slice(0,10)}T12:00:00`)) : '—';
export const today = () => new Date().toLocaleDateString('en-CA');
export const yearStart = () => `${new Date().getFullYear()}-01-01`;
export const initials = (name = '') => name.split(/\s+/).filter(Boolean).slice(0,2).map((part) => part[0]).join('').toUpperCase();
export const statusTone = (status = '') => {
  const value = status.toLowerCase();
  if (/aprov|bom|entrada|conclu|adequada|ativo/.test(value)) return 'success';
  if (/pend|normal|baixo|reserv|estorno|andamento|b/.test(value)) return 'warning';
  if (/rejeit|cr[ií]tico|risco|sa[ií]da|cancel|inativo|aberta/.test(value)) return 'danger';
  return 'muted';
};
export function humanize(value?: string) {
  return (value || '—')
    .replace(/_/g, ' ')
    .toLocaleLowerCase('pt-BR')
    .replace(/(^|[^\p{L}\p{N}])(\p{L})/gu, (_, separator, letter) =>
      separator + letter.toLocaleUpperCase('pt-BR')
    );
}
export function errorMessage(error: unknown) { return error instanceof Error ? error.message : 'Ocorreu um erro inesperado.'; }

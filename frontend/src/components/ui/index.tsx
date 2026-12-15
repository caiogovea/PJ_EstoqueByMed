import { useEffect, useId, useRef } from 'react';
import type { ButtonHTMLAttributes, ReactNode, InputHTMLAttributes, SelectHTMLAttributes, TextareaHTMLAttributes, RefObject } from 'react';
import { LoaderCircle, PackageSearch, Search, X } from 'lucide-react';

export function Button({ children, variant = 'primary', size = 'md', loading, className = '', disabled, ...props }: ButtonHTMLAttributes<HTMLButtonElement> & { variant?: 'primary'|'secondary'|'ghost'|'danger'|'outline'; size?: 'sm'|'md'; loading?: boolean }) {
  return <button className={`btn btn-${variant} btn-${size} ${className}`} disabled={disabled || loading} {...props}>{loading && <LoaderCircle className="spin" size={16}/ >}{children}</button>;
}
export function IconButton({ children, label, className = '', ...props }: ButtonHTMLAttributes<HTMLButtonElement> & { label: string }) {
  return <button className={`icon-button ${className}`} aria-label={label} title={label} {...props}>{children}</button>;
}
export function Field({ label, hint, className = '', children, ...props }: { label?: string; hint?: string; className?: string; children: ReactNode } & { id?: string }) {
  return <label className={`field ${className}`} htmlFor={props.id}>{label && <span className="field-label">{label}</span>}{children}{hint && <small>{hint}</small>}</label>;
}
export function Input(props: InputHTMLAttributes<HTMLInputElement>) { return <input className={`input ${props.className || ''}`} {...props}/>; }
export function Select(props: SelectHTMLAttributes<HTMLSelectElement>) { return <select className={`input select ${props.className || ''}`} {...props}/>; }
export function Textarea(props: TextareaHTMLAttributes<HTMLTextAreaElement>) { return <textarea className={`input textarea ${props.className || ''}`} {...props}/>; }
export function Badge({ children, tone = 'muted' }: { children: ReactNode; tone?: 'success'|'warning'|'danger'|'muted'|'accent' }) { return <span className={`badge badge-${tone}`}>{children}</span>; }
export function Panel({ title, subtitle, action, children, className = '' }: { title?: string; subtitle?: string; action?: ReactNode; children: ReactNode; className?: string }) {
  return <section className={`panel ${className}`}>{(title || action) && <div className="panel-head"><div>{title && <h3>{title}</h3>}{subtitle && <p>{subtitle}</p>}</div>{action}</div>}{children}</section>;
}
export function PageHeader({ title, description, actions }: { eyebrow?: string; title: string; description?: string; actions?: ReactNode }) {
  return <header className="page-header"><div><h1>{title}</h1>{description && <p>{description}</p>}</div>{actions && <div className="page-actions">{actions}</div>}</header>;
}
export function LoadingState({ label = 'Carregando informações...' }: { label?: string }) { return <div className="loading-state"><LoaderCircle className="spin" size={22}/><span>{label}</span></div>; }
export function EmptyState({ title = 'Nenhum registro encontrado', description = 'Os dados aparecerão aqui quando estiverem disponíveis.', action }: { title?: string; description?: string; action?: ReactNode }) { return <div className="empty-state"><div className="empty-mark"><PackageSearch size={20} aria-hidden="true"/></div><strong>{title}</strong><p>{description}</p>{action}</div>; }
export function useDialogFocus<T extends HTMLElement>(dialogRef: RefObject<T>, onClose: () => void, active = true) {
  const closeRef = useRef(onClose);
  useEffect(() => { closeRef.current = onClose; }, [onClose]);
  useEffect(() => {
    if (!active) return;
    const dialog = dialogRef.current;
    if (!dialog) return;
    const previousFocus = document.activeElement instanceof HTMLElement ? document.activeElement : null;
    const getFocusable = () => Array.from(dialog.querySelectorAll<HTMLElement>('a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])')).filter((element) => element.getAttribute('aria-hidden') !== 'true');
    (getFocusable()[0] || dialog).focus();
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') { event.preventDefault(); closeRef.current(); return; }
      if (event.key !== 'Tab') return;
      const focusable = getFocusable();
      if (!focusable.length) { event.preventDefault(); dialog.focus(); return; }
      const first = focusable[0], last = focusable[focusable.length - 1];
      if (event.shiftKey && (document.activeElement === first || !dialog.contains(document.activeElement))) { event.preventDefault(); last.focus(); }
      else if (!event.shiftKey && (document.activeElement === last || !dialog.contains(document.activeElement))) { event.preventDefault(); first.focus(); }
    };
    document.addEventListener('keydown', onKeyDown);
    return () => { document.removeEventListener('keydown', onKeyDown); if (previousFocus?.isConnected) previousFocus.focus(); };
  }, [active, dialogRef]);
}
export function Modal({ title, description, onClose, children, footer, wide = false }: { title: string; description?: string; onClose: () => void; children: ReactNode; footer?: ReactNode; wide?: boolean }) {
  const dialogRef = useRef<HTMLDivElement>(null);
  const titleId = useId();
  useDialogFocus(dialogRef, onClose);
  return <div className="modal-backdrop" onMouseDown={(event) => { if (event.target === event.currentTarget) onClose(); }}><div ref={dialogRef} tabIndex={-1} className={`modal ${wide ? 'modal-wide' : ''}`} role="dialog" aria-modal="true" aria-labelledby={titleId}><div className="modal-head"><div><h2 id={titleId}>{title}</h2>{description && <p>{description}</p>}</div><IconButton label="Fechar" onClick={onClose}><X size={18}/></IconButton></div><div className="modal-body">{children}</div>{footer && <div className="modal-foot">{footer}</div>}</div></div>;
}
export function SearchBox({ value, onChange, placeholder = 'Buscar...' }: { value: string; onChange: (value: string) => void; placeholder?: string }) { return <div className="search-box"><Search size={16} aria-hidden="true"/><input type="search" aria-label={placeholder} value={value} onChange={(event) => onChange(event.target.value)} placeholder={placeholder}/></div>; }
export function Kpi({ label, value, detail, icon, tone = 'default' }: { label: string; value: ReactNode; detail?: string; icon?: ReactNode; tone?: 'default'|'success'|'warning'|'danger' }) { return <div className={`kpi kpi-${tone}`}><div className="kpi-top"><span>{label}</span>{icon && <span className="kpi-icon">{icon}</span>}</div><strong>{value}</strong>{detail && <small>{detail}</small>}</div>; }
export function TableWrap({ children }: { children: ReactNode }) { return <div className="table-wrap">{children}</div>; }

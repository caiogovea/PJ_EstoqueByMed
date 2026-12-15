import { createContext, useCallback, useContext, useMemo, useState } from 'react';
import { CheckCircle2, Info, X, XCircle } from 'lucide-react';
import type { ReactNode } from 'react';

type ToastType = 'success' | 'error' | 'info';
type Toast = { id: number; type: ToastType; message: string };
const ToastContext = createContext<{ notify: (message: string, type?: ToastType) => void }>({ notify: () => undefined });
let counter = 0;
export function ToastProvider({ children }: { children: ReactNode }) {
  const [toasts, setToasts] = useState<Toast[]>([]);
  const notify = useCallback((message: string, type: ToastType = 'success') => {
    const id = ++counter;
    setToasts((current) => [...current, { id, type, message }]);
    window.setTimeout(() => setToasts((current) => current.filter((toast) => toast.id !== id)), 4800);
  }, []);
  const value = useMemo(() => ({ notify }), [notify]);
  return <ToastContext.Provider value={value}>
    {children}
    <div className="toast-stack" aria-live="polite">
      {toasts.map((toast) => <div className={`toast toast-${toast.type}`} key={toast.id}>
        {toast.type === 'success' ? <CheckCircle2 size={18}/> : toast.type === 'error' ? <XCircle size={18}/> : <Info size={18}/>}
        <span>{toast.message}</span><button type="button" className="icon-button" aria-label="Dispensar notificação" onClick={() => setToasts((items) => items.filter((item) => item.id !== toast.id))}><X size={15}/></button>
      </div>)}
    </div>
  </ToastContext.Provider>;
}
export const useToast = () => useContext(ToastContext);

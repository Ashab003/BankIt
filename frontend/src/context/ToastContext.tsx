import { createContext, useCallback, useContext, useState, type ReactNode } from 'react';
import { CircleAlert, CircleCheck, Bell, X } from 'lucide-react';

type ToastType = 'success' | 'error' | 'info';

interface Toast {
  id: number;
  type: ToastType;
  text: string;
}

type ShowToast = (type: ToastType, text: string) => void;

const ToastContext = createContext<ShowToast>(() => {});

const icons = { success: CircleCheck, error: CircleAlert, info: Bell };

let nextId = 1;

// small messages in the corner, at most 3, they disappear by themselves
export function ToastProvider({ children }: { children: ReactNode }) {
  const [toasts, setToasts] = useState<Toast[]>([]);

  const remove = useCallback((id: number) => setToasts((list) => list.filter((toast) => toast.id !== id)), []);

  const showToast = useCallback<ShowToast>(
    (type, text) => {
      const id = nextId++;
      setToasts((list) => [...list.slice(-2), { id, type, text }]);
      setTimeout(() => remove(id), 5000);
    },
    [remove],
  );

  return (
    <ToastContext.Provider value={showToast}>
      {children}
      <div className="toasts" role="status">
        {toasts.map((toast) => {
          const Icon = icons[toast.type];
          return (
            <div key={toast.id} className={`toast ${toast.type}`}>
              <Icon size={20} />
              <span>{toast.text}</span>
              <button className="icon-button" onClick={() => remove(toast.id)} aria-label="Close message">
                <X size={16} />
              </button>
            </div>
          );
        })}
      </div>
    </ToastContext.Provider>
  );
}

export const useToast = () => useContext(ToastContext);

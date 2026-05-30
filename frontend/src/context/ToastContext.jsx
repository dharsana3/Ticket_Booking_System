import { createContext, useContext, useState, useCallback } from 'react';

const ToastContext = createContext(null);

let nextId = 1;

export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([]);

  const dismiss = useCallback((id) => {
    setToasts((cur) => cur.filter((t) => t.id !== id));
  }, []);

  const push = useCallback((message, type = 'info', duration = 4000) => {
    const id = nextId++;
    setToasts((cur) => [...cur, { id, message, type }]);
    setTimeout(() => dismiss(id), duration);
  }, [dismiss]);

  const value = {
    success: (m, d) => push(m, 'success', d),
    error: (m, d) => push(m, 'error', d || 6000),
    info: (m, d) => push(m, 'info', d),
    warning: (m, d) => push(m, 'warning', d),
  };

  return (
    <ToastContext.Provider value={value}>
      {children}
      <div style={{
        position: 'fixed', top: 16, right: 16, display: 'flex',
        flexDirection: 'column', gap: 8, zIndex: 9999,
      }}>
        {toasts.map((t) => (
          <div key={t.id} className={`toast ${t.type}`} onClick={() => dismiss(t.id)}>
            {t.message}
          </div>
        ))}
      </div>
      <style>{`
        .toast {
          background: var(--bg-elev-2);
          border: 1px solid var(--border);
          color: var(--text);
          padding: 12px 16px;
          border-radius: 8px;
          box-shadow: var(--shadow);
          min-width: 240px;
          max-width: 360px;
          cursor: pointer;
          font-size: 14px;
          white-space: pre-wrap;
        }
        .toast.success { border-color: var(--success); }
        .toast.error { border-color: var(--danger); }
        .toast.warning { border-color: var(--warning); }
        .toast.info { border-color: var(--info); }
      `}</style>
    </ToastContext.Provider>
  );
}

export function useToast() {
  const ctx = useContext(ToastContext);
  if (!ctx) throw new Error('useToast must be used inside ToastProvider');
  return ctx;
}

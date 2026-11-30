import { createContext, useCallback, useContext, useState } from 'react';

const ToastContext = createContext(() => {});

const ICONS = {
  success: 'bi-check-circle-fill text-success',
  error: 'bi-x-octagon-fill text-danger',
  warning: 'bi-exclamation-triangle-fill text-warning',
  info: 'bi-info-circle-fill text-primary',
};

/** Wrap the app with this, then call  const toast = useToast();  toast('success', 'Saved!') */
export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([]);

  const show = useCallback((type, message) => {
    const id = Date.now() + Math.random();
    setToasts((t) => [...t, { id, type, message }]);
    setTimeout(() => setToasts((t) => t.filter((x) => x.id !== id)), type === 'error' ? 7000 : 4000);
  }, []);

  return (
    <ToastContext.Provider value={show}>
      {children}
      <div className="toast-container position-fixed top-0 end-0 p-3" style={{ zIndex: 2000 }}>
        {toasts.map((t) => (
          <div key={t.id} className="toast show app-toast" role="alert">
            <div className="toast-body d-flex align-items-start gap-2">
              <i className={`bi ${ICONS[t.type] || ICONS.info} fs-5`} />
              <div className="flex-grow-1">{t.message}</div>
              <button
                type="button"
                className="btn-close btn-sm"
                aria-label="Close"
                onClick={() => setToasts((x) => x.filter((y) => y.id !== t.id))}
              />
            </div>
          </div>
        ))}
      </div>
    </ToastContext.Provider>
  );
}

export const useToast = () => useContext(ToastContext);

/** Small reusable UI pieces used on every page. */

export function Loader({ text = 'Loading...' }) {
  return (
    <div className="d-flex align-items-center justify-content-center gap-2 py-5 text-secondary">
      <div className="spinner-border spinner-border-sm text-primary" role="status" />
      <span>{text}</span>
    </div>
  );
}

export function ErrorAlert({ error, onRetry }) {
  if (!error) return null;
  return (
    <div className="alert alert-danger d-flex align-items-center gap-2" role="alert">
      <i className="bi bi-exclamation-octagon-fill" />
      <div className="flex-grow-1">{error}</div>
      {onRetry && (
        <button type="button" className="btn btn-sm btn-outline-danger" onClick={() => onRetry()}>
          Retry
        </button>
      )}
    </div>
  );
}

export function EmptyState({ icon = 'bi-inbox', title, text, children }) {
  return (
    <div className="empty-state text-center py-5 px-3">
      <div className="empty-icon mx-auto mb-3">
        <i className={`bi ${icon}`} />
      </div>
      <h6 className="fw-semibold mb-1">{title}</h6>
      {text && <p className="text-secondary small mb-3">{text}</p>}
      {children}
    </div>
  );
}

export function StatCard({ icon, label, value, tone = 'indigo', hint }) {
  return (
    <div className="card stat-card h-100">
      <div className="card-body d-flex align-items-center gap-3">
        <div className={`stat-icon tone-${tone}`}>
          <i className={`bi ${icon}`} />
        </div>
        <div>
          <div className="stat-value">{value ?? '-'}</div>
          <div className="stat-label">{label}</div>
          {hint && <div className="small text-secondary">{hint}</div>}
        </div>
      </div>
    </div>
  );
}

const STATUS_CLASS = {
  COMPLETED: 'success',
  SUCCESS: 'success',
  DONE: 'success',
  COMPLETED_WITH_WARNINGS: 'warning',
  WARNING: 'warning',
  RETRY: 'warning',
  RUNNING: 'primary',
  CURRENT: 'primary',
  STARTED: 'primary',
  PENDING: 'secondary',
  INFO: 'info',
  SKIPPED: 'secondary',
  NOT_RUN: 'light',
  FAILED: 'danger',
  KILLED: 'danger',
  BLOCKED: 'danger',
  TIMED_OUT: 'danger',
  STOPPED: 'dark',
  NEVER_RUN: 'light',
};

export function StatusBadge({ status }) {
  const tone = STATUS_CLASS[status] || 'secondary';
  return (
    <span className={`badge rounded-pill status-badge text-bg-${tone}`}>{String(status || '').replaceAll('_', ' ')}</span>
  );
}

export function PageHeader({ icon, title, subtitle, children }) {
  return (
    <div className="page-header d-flex flex-wrap align-items-center justify-content-between gap-3 mb-4">
      <div className="d-flex align-items-center gap-3">
        <div className="page-icon">
          <i className={`bi ${icon}`} />
        </div>
        <div>
          <h1 className="h4 mb-0 fw-bold">{title}</h1>
          {subtitle && <div className="text-secondary small">{subtitle}</div>}
        </div>
      </div>
      <div className="d-flex flex-wrap gap-2">{children}</div>
    </div>
  );
}

export function Modal({ show, title, onClose, children, footer, size = 'lg' }) {
  if (!show) return null;
  return (
    <>
      <div className="modal d-block" tabIndex="-1" role="dialog" onClick={onClose}>
        <div className={`modal-dialog modal-${size} modal-dialog-scrollable`} onClick={(e) => e.stopPropagation()}>
          <div className="modal-content">
            <div className="modal-header">
              <h5 className="modal-title fw-semibold">{title}</h5>
              <button type="button" className="btn-close" aria-label="Close" onClick={onClose} />
            </div>
            <div className="modal-body">{children}</div>
            {footer && <div className="modal-footer">{footer}</div>}
          </div>
        </div>
      </div>
      <div className="modal-backdrop show" />
    </>
  );
}

/** Button that shows a spinner while busy. */
export function BusyButton({ busy, children, className = 'btn btn-primary', ...rest }) {
  return (
    <button type="button" className={className} disabled={busy || rest.disabled} {...rest}>
      {busy && <span className="spinner-border spinner-border-sm me-2" />}
      {children}
    </button>
  );
}

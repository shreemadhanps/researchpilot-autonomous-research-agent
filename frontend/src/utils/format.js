export const fmtDate = (v) =>
  v ? new Date(v).toLocaleDateString(undefined, { day: '2-digit', month: 'short', year: 'numeric' }) : '-';

export const fmtDateTime = (v) =>
  v
    ? new Date(v).toLocaleString(undefined, { day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit' })
    : '-';

export const timeAgo = (v) => {
  if (!v) return '';
  const s = Math.round((Date.now() - new Date(v).getTime()) / 1000);
  if (s < 60) return `${s}s ago`;
  if (s < 3600) return `${Math.round(s / 60)}m ago`;
  if (s < 86400) return `${Math.round(s / 3600)}h ago`;
  return `${Math.round(s / 86400)}d ago`;
};

export const dueLabel = (task) => {
  if (task.completed) return 'Done';
  const h = task.hoursRemaining;
  if (task.overdue) return 'Overdue';
  if (h < 24) return `${h}h left`;
  return `${Math.round(h / 24)}d left`;
};

/** value for <input type="datetime-local"> */
export const toLocalInput = (v) => {
  const d = v ? new Date(v) : new Date(Date.now() + 86400000);
  const pad = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
};

export const truncate = (s, n = 220) => (s && s.length > n ? `${s.slice(0, n).trim()}...` : s || '');

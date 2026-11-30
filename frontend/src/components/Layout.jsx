import { useState } from 'react';
import { Link, NavLink, Outlet, useLocation } from 'react-router-dom';
import logo from '../assets/logo.svg';
import useFetch from '../hooks/useFetch';
import { getAgentStatus } from '../services/agentService';
import { getReminders } from '../services/taskService';

const NAV = [
  { to: '/', icon: 'bi-grid-1x2', label: 'Dashboard' },
  { to: '/discovery', icon: 'bi-search', label: 'Research Discovery' },
  { to: '/analysis', icon: 'bi-stars', label: 'AI Paper Analysis' },
  { to: '/library', icon: 'bi-collection', label: 'Research Library' },
  { to: '/notes', icon: 'bi-journal-text', label: 'Smart Notes' },
  { to: '/planner', icon: 'bi-calendar-check', label: 'Study Planner' },
  { to: '/agent', icon: 'bi-robot', label: 'AI Agent Monitoring' },
  { to: '/reports', icon: 'bi-file-earmark-bar-graph', label: 'Research Reports' },
  { to: '/settings', icon: 'bi-gear', label: 'Settings' },
];

function AgentPill() {
  const { data, error } = useFetch(getAgentStatus, [], { pollMs: 8000 });
  if (error) return <span className="agent-pill offline"><i className="bi bi-plug" /> Backend offline</span>;
  if (!data) return null;
  if (data.killSwitchEngaged) return <span className="agent-pill killed"><i className="bi bi-sign-stop-fill" /> Kill switch ON</span>;
  if (data.running) return <span className="agent-pill running"><span className="pulse-dot" /> Agent running</span>;
  return <span className="agent-pill idle"><i className="bi bi-moon-stars" /> Agent idle</span>;
}

function ReminderBell() {
  const { data } = useFetch(getReminders, [], { pollMs: 60000 });
  const count = data?.length || 0;
  return (
    <Link to="/planner" className="btn btn-light position-relative rounded-circle bell-btn" title="Deadline reminders">
      <i className="bi bi-bell" />
      {count > 0 && <span className="position-absolute top-0 start-100 translate-middle badge rounded-pill bg-danger">{count}</span>}
    </Link>
  );
}

export default function Layout() {
  const [open, setOpen] = useState(false);
  const location = useLocation();
  const current = NAV.find((n) => (n.to === '/' ? location.pathname === '/' : location.pathname.startsWith(n.to)));

  return (
    <div className="app-shell">
      <aside className={`sidebar ${open ? 'open' : ''}`}>
        <div className="brand d-flex align-items-center gap-2 px-3">
          <img src={logo} alt="" width="34" height="34" />
          <div>
            <div className="brand-name">ResearchPilot</div>
            <div className="brand-sub">Autonomous research agent</div>
          </div>
        </div>
        <nav className="nav flex-column px-2 mt-3">
          {NAV.map((n) => (
            <NavLink key={n.to} to={n.to} end={n.to === '/'} className="nav-link side-link" onClick={() => setOpen(false)}>
              <i className={`bi ${n.icon}`} />
              <span>{n.label}</span>
            </NavLink>
          ))}
        </nav>
        <div className="sidebar-foot px-3">
          <div className="small">
            <i className="bi bi-shield-check me-1" /> Kill switch, audit trail and prompt-injection protection active
          </div>
        </div>
      </aside>
      {open && <div className="sidebar-backdrop" onClick={() => setOpen(false)} />}

      <main className="main">
        <header className="topbar d-flex align-items-center gap-3 px-3 px-lg-4">
          <button type="button" className="btn btn-light d-lg-none" onClick={() => setOpen(true)} aria-label="Menu">
            <i className="bi bi-list" />
          </button>
          <div className="fw-semibold text-secondary d-none d-sm-block">{current?.label}</div>
          <div className="ms-auto d-flex align-items-center gap-2">
            <AgentPill />
            <ReminderBell />
          </div>
        </header>
        <div className="content p-3 p-lg-4">
          <Outlet />
        </div>
      </main>
    </div>
  );
}

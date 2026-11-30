import { Link } from 'react-router-dom';
import {
  ArcElement, BarElement, CategoryScale, Chart as ChartJS, Filler, Legend, LinearScale, LineElement, PointElement, Tooltip,
} from 'chart.js';
import { Bar, Doughnut, Line } from 'react-chartjs-2';
import useFetch from '../hooks/useFetch';
import { getDashboard } from '../services/settingsService';
import { EmptyState, ErrorAlert, Loader, PageHeader, StatCard, StatusBadge } from '../components/Common';
import { dueLabel, fmtDate, fmtDateTime, timeAgo, truncate } from '../utils/format';

ChartJS.register(CategoryScale, LinearScale, PointElement, LineElement, BarElement, ArcElement, Tooltip, Legend, Filler);

const PALETTE = ['#4f46e5', '#06b6d4', '#10b981', '#f59e0b', '#ef4444', '#8b5cf6', '#ec4899', '#64748b'];

export default function Dashboard() {
  const { data, loading, error, reload } = useFetch(getDashboard, [], { pollMs: 15000 });

  if (loading && !data) return <Loader text="Loading dashboard..." />;
  if (error && !data) return <ErrorAlert error={error} onRetry={reload} />;
  if (!data) return null;

  const lineData = {
    labels: data.papersPerDay.map((p) => p.label),
    datasets: [{
      label: 'Papers added',
      data: data.papersPerDay.map((p) => p.value),
      borderColor: '#4f46e5',
      backgroundColor: 'rgba(79,70,229,0.12)',
      fill: true,
      tension: 0.35,
      pointRadius: 3,
    }],
  };
  const catData = {
    labels: data.papersByCategory.map((p) => p.label),
    datasets: [{ data: data.papersByCategory.map((p) => p.value), backgroundColor: PALETTE, borderWidth: 0 }],
  };
  const runData = {
    labels: data.runsByStatus.map((p) => p.label.replaceAll('_', ' ')),
    datasets: [{ label: 'Agent runs', data: data.runsByStatus.map((p) => p.value), backgroundColor: PALETTE, borderRadius: 6 }],
  };
  const axisOpts = { plugins: { legend: { display: false } }, scales: { y: { beginAtZero: true, ticks: { precision: 0 } } }, maintainAspectRatio: false };

  return (
    <>
      <PageHeader icon="bi-grid-1x2" title="Dashboard" subtitle="Live overview of your research workspace">
        <Link to="/agent" className="btn btn-primary"><i className="bi bi-robot me-2" />Run the agent</Link>
      </PageHeader>

      <div className="row g-3 mb-4">
        <div className="col-6 col-xl-2"><StatCard icon="bi-collection" label="Research papers" value={data.totalPapers} /></div>
        <div className="col-6 col-xl-2"><StatCard icon="bi-stars" label="Papers analysed" value={data.analysedPapers} tone="cyan" /></div>
        <div className="col-6 col-xl-2"><StatCard icon="bi-journal-text" label="Saved notes" value={data.totalNotes} tone="emerald" /></div>
        <div className="col-6 col-xl-2"><StatCard icon="bi-alarm" label="Upcoming deadlines" value={data.upcomingDeadlines} tone="amber" /></div>
        <div className="col-6 col-xl-2"><StatCard icon="bi-check2-circle" label="Tasks completed" value={data.completedTasks} tone="violet" /></div>
        <div className="col-6 col-xl-2"><StatCard icon="bi-cpu" label="Agent runs" value={data.agentRuns} tone="rose" /></div>
      </div>

      <div className="row g-3 mb-4">
        <div className="col-lg-8">
          <div className="card h-100">
            <div className="card-header-clean">Papers added - last 14 days</div>
            <div className="card-body" style={{ height: 260 }}><Line data={lineData} options={axisOpts} /></div>
          </div>
        </div>
        <div className="col-lg-4">
          <div className="card h-100">
            <div className="card-header-clean d-flex justify-content-between">
              <span>AI agent status</span>
              <Link to="/agent" className="small">Monitor</Link>
            </div>
            <div className="card-body">
              <div className="d-flex align-items-center gap-3 mb-3">
                <div className={`agent-orb ${data.killSwitchEngaged ? 'killed' : data.agentRunning ? 'running' : 'idle'}`}>
                  <i className={`bi ${data.killSwitchEngaged ? 'bi-sign-stop' : 'bi-robot'}`} />
                </div>
                <div>
                  <div className="fw-semibold">
                    {data.killSwitchEngaged ? 'Kill switch engaged' : data.agentRunning ? 'Running a workflow' : 'Idle - waiting for trigger'}
                  </div>
                  <div className="small text-secondary">Last run: <StatusBadge status={data.lastRunStatus} /></div>
                </div>
              </div>
              <div style={{ height: 150 }}>
                {data.runsByStatus.length ? <Bar data={runData} options={axisOpts} /> : <div className="text-secondary small">No runs yet.</div>}
              </div>
            </div>
          </div>
        </div>
      </div>

      <div className="row g-3">
        <div className="col-lg-5">
          <div className="card h-100">
            <div className="card-header-clean d-flex justify-content-between">
              <span>Latest research papers</span>
              <Link to="/library" className="small">Library</Link>
            </div>
            <div className="list-group list-group-flush">
              {data.latestPapers.length === 0 && (
                <EmptyState icon="bi-search" title="No papers yet" text="Search arXiv or run the agent to fill your library." />
              )}
              {data.latestPapers.map((p) => (
                <div key={p.id} className="list-group-item">
                  <div className="fw-semibold small">{truncate(p.title, 90)}</div>
                  <div className="d-flex gap-2 align-items-center small text-secondary mt-1">
                    <span>{fmtDate(p.publishedDate || p.savedAt)}</span>
                    {p.userCategory && <span className="badge text-bg-light border">{p.userCategory}</span>}
                    {p.analysed && <span className="badge badge-ai">analysed</span>}
                  </div>
                </div>
              ))}
            </div>
          </div>
        </div>
        <div className="col-lg-3">
          <div className="card h-100">
            <div className="card-header-clean">Papers by category</div>
            <div className="card-body" style={{ height: 240 }}>
              {data.papersByCategory.length
                ? <Doughnut data={catData} options={{ maintainAspectRatio: false, plugins: { legend: { position: 'bottom', labels: { boxWidth: 10 } } } }} />
                : <div className="text-secondary small">No data yet.</div>}
            </div>
          </div>
        </div>
        <div className="col-lg-4">
          <div className="card mb-3">
            <div className="card-header-clean d-flex justify-content-between">
              <span>Upcoming deadlines</span>
              <Link to="/planner" className="small">Planner</Link>
            </div>
            <ul className="list-group list-group-flush">
              {data.upcomingTasks.length === 0 && <li className="list-group-item small text-secondary">Nothing due in the next 14 days.</li>}
              {data.upcomingTasks.map((t) => (
                <li key={t.id} className="list-group-item d-flex justify-content-between small">
                  <span><i className="bi bi-calendar-event me-2 text-primary" />{t.title}</span>
                  <span className={`fw-semibold ${t.hoursRemaining < 24 ? 'text-danger' : 'text-secondary'}`}>{dueLabel(t)}</span>
                </li>
              ))}
            </ul>
          </div>
          <div className="card">
            <div className="card-header-clean">Recent activities</div>
            <ul className="list-group list-group-flush activity-list">
              {data.recentActivities.length === 0 && <li className="list-group-item small text-secondary">No activity yet.</li>}
              {data.recentActivities.map((a) => (
                <li key={a.id} className="list-group-item small">
                  <div className="d-flex justify-content-between">
                    <span className="fw-semibold">{a.toolName || a.stepName || 'agent'}</span>
                    <span className="text-secondary" title={fmtDateTime(a.createdAt)}>{timeAgo(a.createdAt)}</span>
                  </div>
                  <div className="text-secondary">{truncate(a.message, 90)}</div>
                </li>
              ))}
            </ul>
          </div>
        </div>
      </div>
    </>
  );
}

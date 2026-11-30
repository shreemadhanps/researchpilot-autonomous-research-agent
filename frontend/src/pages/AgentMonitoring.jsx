import { useEffect, useState } from 'react';
import useFetch from '../hooks/useFetch';
import {
  createTopic, deleteTopic, getAgentStatus, getExecutionLogs, getProblems, getToolHistory, getTools, killAgent,
  listExecutions, listTopics, resetKillSwitch, startAgent, stopAgent, traceUrl, updateTopic,
} from '../services/agentService';
import { errorMessage } from '../services/api';
import { useToast } from '../components/ToastProvider';
import { BusyButton, EmptyState, ErrorAlert, Loader, Modal, PageHeader, StatusBadge } from '../components/Common';
import { fmtDateTime, timeAgo } from '../utils/format';

function LogTable({ logs, showExec = false }) {
  if (!logs) return <Loader />;
  if (logs.length === 0) return <div className="text-secondary small p-3">No entries yet.</div>;
  return (
    <div className="table-responsive log-table">
      <table className="table table-sm align-middle mb-0">
        <thead><tr>
          <th>Time</th>{showExec && <th>Run</th>}<th>Step</th><th>Tool</th><th>Status</th><th>Action / message</th><th className="text-end">ms</th>
        </tr></thead>
        <tbody>
          {logs.map((l) => (
            <tr key={l.id} className={`log-${l.status}`}>
              <td className="text-nowrap small text-secondary">{fmtDateTime(l.createdAt)}</td>
              {showExec && <td className="small">{l.executionId ? `#${l.executionId}` : 'manual'}</td>}
              <td className="small text-nowrap">{l.stepNumber != null ? `${l.stepNumber}. ` : ''}{l.stepName || ''}</td>
              <td className="small"><code>{l.toolName || '-'}</code></td>
              <td><StatusBadge status={l.status} />{l.attempt > 1 && <span className="small text-secondary ms-1">try {l.attempt}</span>}</td>
              <td className="small"><div className="fw-semibold">{l.action}</div><div className="text-secondary log-msg">{l.message}</div></td>
              <td className="small text-end text-secondary">{l.durationMs || ''}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

const STEP_ICON = { DONE: 'bi-check-lg', CURRENT: 'bi-arrow-repeat spin', PENDING: 'bi-circle', FAILED: 'bi-x-lg', NOT_RUN: 'bi-dash' };

function PlanStepper({ plan }) {
  if (!plan?.length) return <div className="text-secondary small">No plan yet - start the agent.</div>;
  return (
    <ol className="plan-stepper">
      {plan.map((s) => (
        <li key={s.number} className={`step step-${s.state}`}>
          <span className="step-dot"><i className={`bi ${STEP_ICON[s.state] || 'bi-circle'}`} /></span>
          <div>
            <div className="step-name">{s.number}. {s.name}</div>
            <div className="step-tool"><code>{s.tool}</code></div>
          </div>
        </li>
      ))}
    </ol>
  );
}

function Topics({ topics, reload }) {
  const toast = useToast();
  const [form, setForm] = useState(null);
  const [busy, setBusy] = useState(false);
  const set = (k, v) => setForm((f) => ({ ...f, [k]: v }));

  const save = async () => {
    setBusy(true);
    try {
      const payload = { name: form.name, description: form.description, active: form.active, scheduleEnabled: form.scheduleEnabled,
        intervalHours: Number(form.intervalHours), maxPapers: Number(form.maxPapers) };
      if (form.id) await updateTopic(form.id, payload); else await createTopic(payload);
      toast('success', form.scheduleEnabled ? 'Topic saved - the scheduler will run it automatically' : 'Topic saved');
      setForm(null);
      reload(true);
    } catch (err) { toast('error', errorMessage(err)); } finally { setBusy(false); }
  };

  const remove = async (t) => {
    if (!window.confirm(`Delete topic "${t.name}"? Papers stay in the library.`)) return;
    try { await deleteTopic(t.id); toast('success', 'Topic deleted'); reload(true); } catch (err) { toast('error', errorMessage(err)); }
  };

  return (
    <>
      <div className="d-flex justify-content-between align-items-center p-3">
        <div className="small text-secondary">Topics with a schedule are researched <b>automatically</b> by the scheduler (checked every minute).</div>
        <button type="button" className="btn btn-sm btn-primary" onClick={() => setForm({ name: '', description: '', active: true, scheduleEnabled: true, intervalHours: 24, maxPapers: 5 })}>
          <i className="bi bi-plus-lg me-1" />Add topic
        </button>
      </div>
      <div className="table-responsive">
        <table className="table align-middle mb-0">
          <thead><tr><th>Topic</th><th>Schedule</th><th>Max papers</th><th>Last run</th><th>Next run</th><th /></tr></thead>
          <tbody>
            {topics?.map((t) => (
              <tr key={t.id}>
                <td className="fw-semibold">{t.name}{!t.active && <span className="badge text-bg-secondary ms-2">inactive</span>}</td>
                <td>{t.scheduleEnabled ? <span className="badge text-bg-success">every {t.intervalHours}h</span> : <span className="badge text-bg-light border">manual</span>}</td>
                <td>{t.maxPapers}</td>
                <td className="small">{t.lastRunAt ? timeAgo(t.lastRunAt) : '-'}</td>
                <td className="small">{t.scheduleEnabled && t.nextRunAt ? fmtDateTime(t.nextRunAt) : '-'}</td>
                <td className="text-end text-nowrap">
                  <button type="button" className="btn btn-sm btn-light" onClick={() => setForm({ ...t })}><i className="bi bi-pencil" /></button>
                  <button type="button" className="btn btn-sm btn-light text-danger" onClick={() => remove(t)}><i className="bi bi-trash" /></button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <Modal show={!!form} size="md" title={form?.id ? 'Edit topic' : 'New research topic'} onClose={() => setForm(null)}
        footer={<><button type="button" className="btn btn-light" onClick={() => setForm(null)}>Cancel</button><BusyButton busy={busy} onClick={save}>Save</BusyButton></>}>
        {form && (
          <div className="row g-3">
            <div className="col-12"><label className="form-label small fw-semibold">Topic (used as the arXiv query)</label>
              <input className="form-control" value={form.name} maxLength={200} onChange={(e) => set('name', e.target.value)} /></div>
            <div className="col-12"><label className="form-label small fw-semibold">Description</label>
              <input className="form-control" value={form.description || ''} maxLength={1000} onChange={(e) => set('description', e.target.value)} /></div>
            <div className="col-6"><label className="form-label small fw-semibold">Run every (hours)</label>
              <input type="number" min={1} max={168} className="form-control" value={form.intervalHours} onChange={(e) => set('intervalHours', e.target.value)} /></div>
            <div className="col-6"><label className="form-label small fw-semibold">Max papers per run</label>
              <input type="number" min={1} max={20} className="form-control" value={form.maxPapers} onChange={(e) => set('maxPapers', e.target.value)} /></div>
            <div className="col-6 form-check form-switch ms-2"><input className="form-check-input" type="checkbox" id="sch" checked={form.scheduleEnabled} onChange={(e) => set('scheduleEnabled', e.target.checked)} />
              <label className="form-check-label" htmlFor="sch">Run automatically</label></div>
            <div className="col-5 form-check form-switch"><input className="form-check-input" type="checkbox" id="act" checked={form.active} onChange={(e) => set('active', e.target.checked)} />
              <label className="form-check-label" htmlFor="act">Active</label></div>
          </div>
        )}
      </Modal>
    </>
  );
}

export default function AgentMonitoring() {
  const toast = useToast();
  const status = useFetch(getAgentStatus, [], { pollMs: 2000 });
  const topics = useFetch(listTopics, []);
  const [tab, setTab] = useState('live');
  const [topicId, setTopicId] = useState('');
  const [customTopic, setCustomTopic] = useState('');
  const [maxPapers, setMaxPapers] = useState(3);
  const [busy, setBusy] = useState('');
  const [logs, setLogs] = useState(null);
  const [selectedRun, setSelectedRun] = useState(null);
  const [other, setOther] = useState(null);

  const s = status.data;
  const exec = s?.currentOrLastExecution;
  const runId = selectedRun || exec?.id;

  // live log of the current / selected run
  useEffect(() => {
    if (!runId) { setLogs([]); return undefined; }
    let alive = true;
    const load = () => getExecutionLogs(runId).then((l) => alive && setLogs(l)).catch(() => {});
    load();
    const t = setInterval(load, 2000);
    return () => { alive = false; clearInterval(t); };
  }, [runId]);

  // other tabs
  useEffect(() => {
    setOther(null);
    const loaders = { tools: getToolHistory, problems: getProblems, runs: listExecutions, registry: getTools };
    if (loaders[tab]) loaders[tab]().then(setOther).catch((e) => toast('error', errorMessage(e)));
  }, [tab, exec?.status, toast]);

  useEffect(() => {
    if (!topicId && topics.data?.length) setTopicId(String(topics.data[0].id));
  }, [topics.data, topicId]);

  const act = async (name, fn, okMsg) => {
    setBusy(name);
    try { await fn(); if (okMsg) toast('success', okMsg); status.reload(true); topics.reload(true); } catch (err) { toast('error', errorMessage(err)); } finally { setBusy(''); }
  };

  const start = () => {
    const payload = topicId === 'custom' ? { topic: customTopic, maxPapers } : { topicId: Number(topicId), maxPapers };
    if (topicId === 'custom' && customTopic.trim().length < 2) { toast('warning', 'Type a topic'); return; }
    setSelectedRun(null);
    act('start', () => startAgent(payload), 'Agent started - watch it work below');
  };

  const kill = () => {
    const reason = window.prompt('KILL SWITCH\n\nThis blocks all new tool calls and cancels running requests.\nReason (optional):', 'Emergency stop by user');
    if (reason === null) return;
    act('kill', () => killAgent(reason), 'Kill switch engaged - all tool calls blocked');
  };

  if (status.loading && !s) return <Loader text="Connecting to the agent..." />;
  if (status.error && !s) return <ErrorAlert error={status.error} onRetry={status.reload} />;

  return (
    <>
      <PageHeader icon="bi-robot" title="AI Agent Monitoring" subtitle="Autonomous workflow: plan, tools, verification, retries, audit trail" />

      {s.killSwitchEngaged && (
        <div className="alert kill-banner d-flex align-items-center gap-3">
          <i className="bi bi-sign-stop-fill fs-3" />
          <div className="flex-grow-1">
            <div className="fw-bold">KILL SWITCH ENGAGED</div>
            <div className="small">{s.killSwitchReason} &middot; since {fmtDateTime(s.killSwitchEngagedAt)}. All external tool calls, manual and scheduled runs are blocked.</div>
          </div>
          <BusyButton busy={busy === 'reset'} className="btn btn-light" disabled={s.running} onClick={() => act('reset', resetKillSwitch, 'Kill switch reset')}>Reset kill switch</BusyButton>
        </div>
      )}

      <div className="row g-3 mb-3">
        <div className="col-lg-8">
          <div className="card h-100">
            <div className="card-body">
              <div className="d-flex flex-wrap align-items-center gap-3 mb-3">
                <div className={`agent-orb ${s.killSwitchEngaged ? 'killed' : s.running ? 'running' : 'idle'}`}><i className="bi bi-robot" /></div>
                <div className="flex-grow-1">
                  <div className="fw-bold fs-5">{s.killSwitchEngaged ? 'Blocked' : s.running ? (s.stopRequested ? 'Stopping...' : 'Running') : 'Idle'}</div>
                  <div className="small text-secondary">
                    Analysis tool: <code>{s.analysisTool}</code> &middot; timeout {s.executionTimeoutSeconds}s &middot; max {s.maxRetries} attempts per tool call
                  </div>
                </div>
                {s.running && (
                  <BusyButton busy={busy === 'stop'} className="btn btn-outline-dark" disabled={s.stopRequested} onClick={() => act('stop', stopAgent, 'Stop requested')}>
                    <i className="bi bi-stop-circle me-1" />Stop agent
                  </BusyButton>
                )}
                <BusyButton busy={busy === 'kill'} className="btn btn-danger kill-btn" disabled={s.killSwitchEngaged} onClick={kill}>
                  <i className="bi bi-sign-stop-fill me-1" />KILL SWITCH
                </BusyButton>
              </div>

              <div className="row g-2 align-items-end">
                <div className="col-md-5">
                  <label className="form-label small fw-semibold">Research topic</label>
                  <select className="form-select" value={topicId} onChange={(e) => setTopicId(e.target.value)}>
                    {topics.data?.map((t) => <option key={t.id} value={t.id}>{t.name}</option>)}
                    <option value="custom">+ Type a new topic...</option>
                  </select>
                </div>
                {topicId === 'custom' && (
                  <div className="col-md-4">
                    <label className="form-label small fw-semibold">New topic</label>
                    <input className="form-control" value={customTopic} maxLength={200} onChange={(e) => setCustomTopic(e.target.value)} placeholder="e.g. graph neural networks" />
                  </div>
                )}
                <div className="col-4 col-md-1">
                  <label className="form-label small fw-semibold">Papers</label>
                  <input type="number" min={1} max={20} className="form-control" value={maxPapers} onChange={(e) => setMaxPapers(Number(e.target.value))} />
                </div>
                <div className="col-8 col-md-2 d-grid">
                  <BusyButton busy={busy === 'start'} className="btn btn-primary" disabled={s.running || s.killSwitchEngaged} onClick={start}>
                    <span className="text-nowrap"><i className="bi bi-play-fill me-1" />Start agent</span>
                  </BusyButton>
                </div>
              </div>
            </div>
          </div>
        </div>
        <div className="col-lg-4">
          <div className="card h-100">
            <div className="card-header-clean d-flex justify-content-between align-items-center">
              <span>{exec ? `Run #${exec.id} - ${exec.topicName}` : 'No runs yet'}</span>
              {exec && <StatusBadge status={exec.status} />}
            </div>
            <div className="card-body">
              {exec ? (
                <>
                  <div className="small text-secondary mb-2">{exec.triggerType} trigger &middot; started {fmtDateTime(exec.startedAt)}</div>
                  <div className="small mb-2"><b>Current step:</b> {exec.currentStep}</div>
                  <div className="progress mb-3" style={{ height: 8 }}>
                    <div className={`progress-bar ${s.running ? 'progress-bar-striped progress-bar-animated' : ''}`} style={{ width: `${(exec.completedSteps / Math.max(exec.totalSteps, 1)) * 100}%` }} />
                  </div>
                  <div className="row g-2 text-center counters">
                    {[['Found', exec.papersFound], ['Skipped', exec.papersSkipped], ['Analysed', exec.papersAnalysed], ['Saved', exec.papersSaved], ['Notes', exec.notesCreated], ['Warnings', exec.warnings]].map(([k, v]) => (
                      <div className="col-4" key={k}><div className="counter"><div className="fw-bold fs-5">{v}</div><div className="small text-secondary">{k}</div></div></div>
                    ))}
                  </div>
                  {exec.errorMessage && <div className="alert alert-warning small mt-3 mb-0">{exec.errorMessage}</div>}
                  {exec.tracePath && <a className="btn btn-sm btn-outline-secondary mt-3" href={traceUrl(exec.id)}><i className="bi bi-download me-1" />Execution trace (JSON)</a>}
                </>
              ) : <div className="text-secondary small">Start the agent or enable a schedule.</div>}
            </div>
          </div>
        </div>
      </div>

      <div className="row g-3">
        <div className="col-lg-4">
          <div className="card h-100">
            <div className="card-header-clean">Plan &amp; task progress</div>
            <div className="card-body"><PlanStepper plan={exec?.plan} /></div>
          </div>
        </div>
        <div className="col-lg-8">
          <div className="card h-100">
            <div className="card-header-clean p-0">
              <ul className="nav nav-tabs px-2 pt-2">
                {[['live', 'Execution log'], ['tools', 'Tool history'], ['problems', 'Errors & warnings'], ['runs', 'Run history'], ['schedules', 'Topics & schedules'], ['registry', 'Tools']].map(([k, v]) => (
                  <li className="nav-item" key={k}>
                    <button type="button" className={`nav-link ${tab === k ? 'active' : ''}`} onClick={() => setTab(k)}>{v}</button>
                  </li>
                ))}
              </ul>
            </div>
            <div className="card-body p-0">
              {tab === 'live' && (
                <>
                  {selectedRun && <div className="px-3 pt-2 small">Showing run #{selectedRun} <button type="button" className="btn btn-link btn-sm" onClick={() => setSelectedRun(null)}>back to latest</button></div>}
                  <LogTable logs={logs} />
                </>
              )}
              {tab === 'tools' && <LogTable logs={other} showExec />}
              {tab === 'problems' && (other?.length === 0 ? <EmptyState icon="bi-shield-check" title="No errors or warnings" /> : <LogTable logs={other} showExec />)}
              {tab === 'runs' && (!other ? <Loader /> : (
                <div className="table-responsive">
                  <table className="table table-hover align-middle mb-0">
                    <thead><tr><th>#</th><th>Topic</th><th>Trigger</th><th>Status</th><th>Saved</th><th>Started</th><th /></tr></thead>
                    <tbody>
                      {other.map((r) => (
                        <tr key={r.id}>
                          <td>{r.id}</td><td>{r.topicName}</td><td className="small">{r.triggerType}</td><td><StatusBadge status={r.status} /></td>
                          <td>{r.papersSaved}/{r.papersFound}</td><td className="small">{fmtDateTime(r.startedAt)}</td>
                          <td className="text-end text-nowrap">
                            <button type="button" className="btn btn-sm btn-light" onClick={() => { setSelectedRun(r.id); setTab('live'); }}>Logs</button>
                            {r.tracePath && <a className="btn btn-sm btn-light" href={traceUrl(r.id)} title="Download trace"><i className="bi bi-download" /></a>}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              ))}
              {tab === 'schedules' && <Topics topics={topics.data} reload={topics.reload} />}
              {tab === 'registry' && (!other ? <Loader /> : (
                <ul className="list-group list-group-flush">
                  {other.map((t) => <li key={t.name} className="list-group-item"><code>{t.name}</code><div className="small text-secondary">{t.description}</div></li>)}
                  <li className="list-group-item small text-secondary"><i className="bi bi-shield-lock me-1" />Allow-list: the agent has no delete, e-mail or payment tools. Destructive tools are refused at start-up.</li>
                </ul>
              ))}
            </div>
          </div>
        </div>
      </div>
    </>
  );
}

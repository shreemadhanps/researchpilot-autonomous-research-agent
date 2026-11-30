import { useEffect, useState } from 'react';
import useFetch from '../hooks/useFetch';
import { getSettings, saveSettings } from '../services/settingsService';
import { errorMessage } from '../services/api';
import { useToast } from '../components/ToastProvider';
import { BusyButton, ErrorAlert, Loader, PageHeader } from '../components/Common';

function Switch({ id, label, checked, onChange, hint }) {
  return (
    <div className="form-check form-switch mb-2">
      <input className="form-check-input" type="checkbox" id={id} checked={!!checked} onChange={(e) => onChange(e.target.checked)} />
      <label className="form-check-label" htmlFor={id}>{label}</label>
      {hint && <div className="small text-secondary">{hint}</div>}
    </div>
  );
}

export default function Settings() {
  const toast = useToast();
  const { data, loading, error, reload } = useFetch(getSettings, []);
  const [form, setForm] = useState(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => { if (data) setForm(data); }, [data]);
  const set = (k, v) => setForm((f) => ({ ...f, [k]: v }));

  const save = async () => {
    setSaving(true);
    try {
      const saved = await saveSettings({
        fullName: form.fullName, email: form.email || null, institution: form.institution, researchInterests: form.researchInterests,
        preferredTopics: form.preferredTopics, notificationsEnabled: form.notificationsEnabled, reminderHoursBefore: Number(form.reminderHoursBefore),
        aiEnabled: form.aiEnabled, aiModel: form.aiModel || '', maxPapersPerRun: Number(form.maxPapersPerRun), weeklyReportEnabled: form.weeklyReportEnabled,
      });
      setForm(saved);
      toast('success', 'Settings saved');
    } catch (err) { toast('error', errorMessage(err)); } finally { setSaving(false); }
  };

  if (loading && !form) return <Loader />;
  if (error && !form) return <ErrorAlert error={error} onRetry={reload} />;
  if (!form) return null;

  return (
    <>
      <PageHeader icon="bi-gear" title="Settings" subtitle="Profile, research interests, notifications and AI configuration">
        <BusyButton busy={saving} onClick={save}><i className="bi bi-save me-1" />Save settings</BusyButton>
      </PageHeader>

      <div className="row g-4">
        <div className="col-lg-6">
          <div className="card mb-4">
            <div className="card-header-clean"><i className="bi bi-person-circle me-2" />User profile</div>
            <div className="card-body row g-3">
              <div className="col-12"><label className="form-label small fw-semibold">Full name</label>
                <input className="form-control" value={form.fullName || ''} maxLength={120} onChange={(e) => set('fullName', e.target.value)} /></div>
              <div className="col-md-6"><label className="form-label small fw-semibold">E-mail</label>
                <input type="email" className="form-control" value={form.email || ''} maxLength={200} onChange={(e) => set('email', e.target.value)} /></div>
              <div className="col-md-6"><label className="form-label small fw-semibold">Institution</label>
                <input className="form-control" value={form.institution || ''} maxLength={200} onChange={(e) => set('institution', e.target.value)} /></div>
            </div>
          </div>
          <div className="card">
            <div className="card-header-clean"><i className="bi bi-lightbulb me-2" />Research interests</div>
            <div className="card-body">
              <label className="form-label small fw-semibold">Research interests</label>
              <textarea className="form-control mb-3" rows={3} maxLength={2000} value={form.researchInterests || ''} onChange={(e) => set('researchInterests', e.target.value)}
                placeholder="e.g. NLP for low-resource languages, efficient transformers" />
              <label className="form-label small fw-semibold">Preferred topics (comma separated)</label>
              <input className="form-control" maxLength={2000} value={form.preferredTopics || ''} onChange={(e) => set('preferredTopics', e.target.value)}
                placeholder="retrieval augmented generation, graph neural networks" />
              <div className="small text-secondary mt-2">Tip: add each topic on the Agent Monitoring page with a schedule to research it automatically.</div>
            </div>
          </div>
        </div>

        <div className="col-lg-6">
          <div className="card mb-4">
            <div className="card-header-clean"><i className="bi bi-bell me-2" />Notifications</div>
            <div className="card-body">
              <Switch id="notif" label="In-app deadline reminders" checked={form.notificationsEnabled} onChange={(v) => set('notificationsEnabled', v)}
                hint="Reminders are shown inside the app only. The app never sends e-mails or messages." />
              <label className="form-label small fw-semibold mt-2">Remind me this many hours before a deadline</label>
              <input type="number" min={1} max={336} className="form-control w-50" value={form.reminderHoursBefore} onChange={(e) => set('reminderHoursBefore', e.target.value)} />
              <div className="mt-3"><Switch id="weekly" label="Generate a weekly report automatically (Mondays 08:00)" checked={form.weeklyReportEnabled} onChange={(v) => set('weeklyReportEnabled', v)} /></div>
            </div>
          </div>
          <div className="card">
            <div className="card-header-clean"><i className="bi bi-stars me-2" />AI configuration</div>
            <div className="card-body">
              <div className={`alert ${form.geminiConfigured ? 'alert-success' : 'alert-warning'} small`}>
                {form.geminiConfigured
                  ? <>Gemini API key configured (<code>{form.maskedApiKey}</code>). Effective model: <code>{form.effectiveModel}</code></>
                  : <>No Gemini API key found. Put <code>GEMINI_API_KEY=...</code> in <code>backend\.env</code> and restart the backend. Until then the agent uses the offline analyser.</>}
                <div className="mt-1 text-secondary">For security the key can only be set in .env - it is never sent to the browser.</div>
              </div>
              <Switch id="ai" label="Use Gemini for analysis" checked={form.aiEnabled} onChange={(v) => set('aiEnabled', v)} hint="Off = offline heuristic analysis only (no external AI calls)." />
              <div className="row g-3 mt-1">
                <div className="col-md-7"><label className="form-label small fw-semibold">Gemini model (empty = default from application.properties)</label>
                  <input className="form-control" value={form.aiModel || ''} maxLength={100} placeholder="gemini-3.5-flash" onChange={(e) => set('aiModel', e.target.value)} /></div>
                <div className="col-md-5"><label className="form-label small fw-semibold">Default papers per run</label>
                  <input type="number" min={1} max={20} className="form-control" value={form.maxPapersPerRun} onChange={(e) => set('maxPapersPerRun', e.target.value)} /></div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </>
  );
}

import { useState } from 'react';
import useFetch from '../hooks/useFetch';
import { createTask, deleteTask, getReminders, listTasks, toggleTask, updateTask } from '../services/taskService';
import { errorMessage } from '../services/api';
import { useToast } from '../components/ToastProvider';
import { BusyButton, EmptyState, ErrorAlert, Loader, Modal, PageHeader } from '../components/Common';
import { dueLabel, fmtDateTime, toLocalInput } from '../utils/format';

const TYPES = { ASSIGNMENT: 'Assignment', EXAM: 'Examination', RESEARCH_DEADLINE: 'Research deadline', READING: 'Reading', OTHER: 'Other' };
const TYPE_ICON = { ASSIGNMENT: 'bi-pencil-square', EXAM: 'bi-mortarboard', RESEARCH_DEADLINE: 'bi-flag', READING: 'bi-book', OTHER: 'bi-three-dots' };
const PRIORITY_CLASS = { HIGH: 'danger', MEDIUM: 'warning', LOW: 'secondary' };

const blank = () => ({ id: null, title: '', description: '', taskType: 'ASSIGNMENT', dueDate: toLocalInput(), priority: 'MEDIUM' });

export default function StudyPlanner() {
  const toast = useToast();
  const [status, setStatus] = useState('pending');
  const [type, setType] = useState('');
  const tasks = useFetch(() => listTasks(status, type), [status, type]);
  const reminders = useFetch(getReminders, []);
  const [form, setForm] = useState(null);
  const [saving, setSaving] = useState(false);

  const reloadAll = () => { tasks.reload(true); reminders.reload(true); };
  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));

  const save = async () => {
    if (!form.title.trim()) { toast('warning', 'Please enter a title'); return; }
    setSaving(true);
    try {
      const payload = { title: form.title, description: form.description, taskType: form.taskType, priority: form.priority, dueDate: `${form.dueDate}:00` };
      if (form.id) await updateTask(form.id, payload); else await createTask(payload);
      toast('success', form.id ? 'Task updated' : 'Task added');
      setForm(null);
      reloadAll();
    } catch (err) {
      toast('error', errorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  const toggle = async (t) => {
    try { await toggleTask(t.id); reloadAll(); } catch (err) { toast('error', errorMessage(err)); }
  };

  const remove = async (t) => {
    if (!window.confirm(`Delete "${t.title}"?`)) return;
    try { await deleteTask(t.id); toast('success', 'Task deleted'); reloadAll(); } catch (err) { toast('error', errorMessage(err)); }
  };

  return (
    <>
      <PageHeader icon="bi-calendar-check" title="Study Planner" subtitle="Assignments, examinations and research deadlines">
        <button type="button" className="btn btn-primary" onClick={() => setForm(blank())}><i className="bi bi-plus-lg me-1" />Add task</button>
      </PageHeader>

      {reminders.data?.length > 0 && (
        <div className="card reminder-card mb-4">
          <div className="card-body">
            <div className="fw-semibold mb-2"><i className="bi bi-bell-fill me-2" />Reminders ({reminders.data.length})</div>
            <div className="d-flex flex-wrap gap-2">
              {reminders.data.map((t) => (
                <span key={t.id} className={`reminder-chip ${t.overdue ? 'overdue' : ''}`}>
                  <i className={`bi ${TYPE_ICON[t.taskType]} me-1`} />{t.title} &middot; {t.overdue ? 'overdue' : `due ${fmtDateTime(t.dueDate)}`}
                </span>
              ))}
            </div>
          </div>
        </div>
      )}

      <div className="d-flex flex-wrap gap-2 mb-3">
        <div className="btn-group">
          {['pending', 'overdue', 'completed', 'all'].map((s) => (
            <button type="button" key={s} className={`btn btn-sm ${status === s ? 'btn-primary' : 'btn-outline-primary'}`} onClick={() => setStatus(s)}>
              {s[0].toUpperCase() + s.slice(1)}
            </button>
          ))}
        </div>
        <select className="form-select form-select-sm w-auto" value={type} onChange={(e) => setType(e.target.value)}>
          <option value="">All types</option>
          {Object.entries(TYPES).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
        </select>
      </div>

      <ErrorAlert error={tasks.error} onRetry={tasks.reload} />
      {tasks.loading && !tasks.data && <Loader />}
      {tasks.data?.length === 0 && <EmptyState icon="bi-calendar2-check" title="No tasks here" text="Add your assignments, exams and research deadlines." />}

      <div className="card">
        <ul className="list-group list-group-flush">
          {tasks.data?.map((t) => (
            <li key={t.id} className={`list-group-item task-row d-flex align-items-center gap-3 ${t.completed ? 'done' : ''}`}>
              <input type="checkbox" className="form-check-input fs-5 m-0" checked={t.completed} onChange={() => toggle(t)} title="Mark complete" />
              <div className={`task-type-icon type-${t.taskType}`}><i className={`bi ${TYPE_ICON[t.taskType]}`} /></div>
              <div className="flex-grow-1">
                <div className="fw-semibold task-title">{t.title}</div>
                <div className="small text-secondary">{TYPES[t.taskType]} &middot; {fmtDateTime(t.dueDate)}{t.description ? ` - ${t.description}` : ''}</div>
              </div>
              <span className={`badge text-bg-${PRIORITY_CLASS[t.priority] || 'secondary'}`}>{t.priority}</span>
              <span className={`small fw-semibold due-label ${t.overdue ? 'text-danger' : t.hoursRemaining < 48 && !t.completed ? 'text-warning-emphasis' : 'text-secondary'}`}>{dueLabel(t)}</span>
              <button type="button" className="btn btn-sm btn-light" onClick={() => setForm({ ...t, dueDate: toLocalInput(t.dueDate) })}><i className="bi bi-pencil" /></button>
              <button type="button" className="btn btn-sm btn-light text-danger" onClick={() => remove(t)}><i className="bi bi-trash" /></button>
            </li>
          ))}
        </ul>
      </div>

      <Modal show={!!form} size="md" title={form?.id ? 'Edit task' : 'Add task'} onClose={() => setForm(null)}
        footer={<><button type="button" className="btn btn-light" onClick={() => setForm(null)}>Cancel</button><BusyButton busy={saving} onClick={save}>Save</BusyButton></>}>
        {form && (
          <div className="row g-3">
            <div className="col-12"><label className="form-label small fw-semibold">Title</label>
              <input className="form-control" value={form.title} maxLength={200} onChange={set('title')} /></div>
            <div className="col-6"><label className="form-label small fw-semibold">Type</label>
              <select className="form-select" value={form.taskType} onChange={set('taskType')}>
                {Object.entries(TYPES).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
              </select></div>
            <div className="col-6"><label className="form-label small fw-semibold">Priority</label>
              <select className="form-select" value={form.priority} onChange={set('priority')}>
                <option>LOW</option><option>MEDIUM</option><option>HIGH</option>
              </select></div>
            <div className="col-12"><label className="form-label small fw-semibold">Due date</label>
              <input type="datetime-local" className="form-control" value={form.dueDate} onChange={set('dueDate')} /></div>
            <div className="col-12"><label className="form-label small fw-semibold">Description</label>
              <textarea className="form-control" rows={3} maxLength={2000} value={form.description || ''} onChange={set('description')} /></div>
          </div>
        )}
      </Modal>
    </>
  );
}

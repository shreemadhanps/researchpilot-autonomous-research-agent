import { useEffect, useState } from 'react';
import useFetch from '../hooks/useFetch';
import { deleteReport, downloadReportPdf, generateReport, listReports } from '../services/reportService';
import { errorMessage } from '../services/api';
import { useToast } from '../components/ToastProvider';
import MarkdownLite from '../components/MarkdownLite';
import { BusyButton, EmptyState, ErrorAlert, Loader, PageHeader } from '../components/Common';
import { fmtDateTime } from '../utils/format';

export default function Reports() {
  const toast = useToast();
  const reports = useFetch(listReports, []);
  const [selected, setSelected] = useState(null);
  const [days, setDays] = useState(7);
  const [busy, setBusy] = useState('');

  useEffect(() => {
    if (!selected && reports.data?.length) setSelected(reports.data[0]);
  }, [reports.data, selected]);

  const generate = async () => {
    setBusy('gen');
    try {
      const r = await generateReport(days);
      toast('success', 'Report generated');
      await reports.reload(true);
      setSelected(r);
    } catch (err) { toast('error', errorMessage(err)); } finally { setBusy(''); }
  };

  const download = async () => {
    setBusy('pdf');
    try { await downloadReportPdf(selected.id, selected.title); } catch (err) { toast('error', errorMessage(err)); } finally { setBusy(''); }
  };

  const remove = async () => {
    if (!window.confirm('Delete this report?')) return;
    try { await deleteReport(selected.id); toast('success', 'Report deleted'); setSelected(null); reports.reload(true); } catch (err) { toast('error', errorMessage(err)); }
  };

  return (
    <>
      <PageHeader icon="bi-file-earmark-bar-graph" title="Research Reports" subtitle="Weekly reports and per-run agent reports, generated from H2 data">
        <select className="form-select w-auto" value={days} onChange={(e) => setDays(Number(e.target.value))}>
          <option value={7}>Last 7 days</option><option value={14}>Last 14 days</option><option value={30}>Last 30 days</option>
        </select>
        <BusyButton busy={busy === 'gen'} onClick={generate}><i className="bi bi-magic me-1" />Generate report</BusyButton>
      </PageHeader>

      <ErrorAlert error={reports.error} onRetry={reports.reload} />
      {reports.loading && !reports.data && <Loader />}
      {reports.data?.length === 0 && (
        <EmptyState icon="bi-file-earmark-text" title="No reports yet" text="Generate a weekly report now, or run the agent - it writes a report at the end of every run." />
      )}

      {reports.data?.length > 0 && (
        <div className="row g-4">
          <div className="col-lg-4">
            <div className="list-group report-list">
              {reports.data.map((r) => (
                <button type="button" key={r.id} className={`list-group-item list-group-item-action ${selected?.id === r.id ? 'active-note' : ''}`} onClick={() => setSelected(r)}>
                  <div className="d-flex justify-content-between gap-2">
                    <span className="fw-semibold small">{r.title}</span>
                    <span className={`badge ${r.reportType === 'WEEKLY' ? 'text-bg-primary' : 'badge-ai'} flex-shrink-0`}>{r.reportType === 'WEEKLY' ? 'weekly' : 'agent run'}</span>
                  </div>
                  <div className="small text-secondary">{r.newPapersCount} papers &middot; {r.analysedPapersCount} analysed &middot; {fmtDateTime(r.createdAt)}</div>
                </button>
              ))}
            </div>
          </div>
          <div className="col-lg-8">
            {selected && (
              <div className="card">
                <div className="card-header-clean d-flex justify-content-between align-items-center">
                  <div className="d-flex gap-3 small">
                    <span><b>{selected.newPapersCount}</b> new papers</span>
                    <span><b>{selected.analysedPapersCount}</b> analysed</span>
                    <span><b>{selected.notesCount}</b> notes</span>
                  </div>
                  <div className="d-flex gap-2">
                    <button type="button" className="btn btn-sm btn-outline-danger" onClick={remove}><i className="bi bi-trash" /></button>
                    <BusyButton busy={busy === 'pdf'} className="btn btn-sm btn-primary" onClick={download}><i className="bi bi-file-earmark-pdf me-1" />Download PDF</BusyButton>
                  </div>
                </div>
                <div className="card-body report-body"><MarkdownLite text={selected.content} /></div>
              </div>
            )}
          </div>
        </div>
      )}
    </>
  );
}

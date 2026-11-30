import { useRef, useState } from 'react';
import useFetch from '../hooks/useFetch';
import { listAnalyses, uploadPdf } from '../services/analysisService';
import { getSettings } from '../services/settingsService';
import { errorMessage } from '../services/api';
import { useToast } from '../components/ToastProvider';
import AnalysisView from '../components/AnalysisView';
import { BusyButton, EmptyState, ErrorAlert, Loader, PageHeader } from '../components/Common';
import { fmtDateTime } from '../utils/format';

export default function PaperAnalysis() {
  const toast = useToast();
  const fileRef = useRef(null);
  const [file, setFile] = useState(null);
  const [title, setTitle] = useState('');
  const [category, setCategory] = useState('');
  const [progress, setProgress] = useState(0);
  const [busy, setBusy] = useState(false);
  const [result, setResult] = useState(null);
  const [error, setError] = useState(null);
  const [openId, setOpenId] = useState(null);
  const history = useFetch(listAnalyses, []);
  const settings = useFetch(getSettings, []);

  const pick = (f) => {
    if (!f) return;
    if (!f.name.toLowerCase().endsWith('.pdf')) {
      toast('warning', 'Please choose a .pdf file');
      return;
    }
    if (f.size > 20 * 1024 * 1024) {
      toast('warning', 'The file is larger than 20 MB');
      return;
    }
    setFile(f);
  };

  const submit = async () => {
    if (!file) {
      toast('warning', 'Choose a PDF first');
      return;
    }
    setBusy(true);
    setError(null);
    setResult(null);
    setProgress(0);
    try {
      const data = await uploadPdf(file, title, category, setProgress);
      setResult(data);
      toast('success', 'PDF analysed and saved to your library');
      setFile(null);
      setTitle('');
      if (fileRef.current) fileRef.current.value = '';
      history.reload(true);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const s = settings.data;
  return (
    <>
      <PageHeader icon="bi-stars" title="AI Paper Analysis" subtitle="Upload a PDF - text is extracted and analysed by Gemini" />

      {s && !s.geminiConfigured && (
        <div className="alert alert-info small">
          <i className="bi bi-info-circle me-2" />
          No Gemini API key is configured, so analyses use the <b>offline heuristic analyser</b>. Add GEMINI_API_KEY to
          backend\.env and restart the backend to enable AI analysis.
        </div>
      )}

      <div className="row g-4">
        <div className="col-lg-5">
          <div className="card">
            <div className="card-body">
              <div
                className={`dropzone ${file ? 'has-file' : ''}`}
                onClick={() => fileRef.current?.click()}
                onDragOver={(e) => e.preventDefault()}
                onDrop={(e) => { e.preventDefault(); pick(e.dataTransfer.files[0]); }}
                role="button"
                tabIndex={0}
              >
                <i className={`bi ${file ? 'bi-file-earmark-pdf-fill text-danger' : 'bi-cloud-arrow-up'} fs-1`} />
                <div className="fw-semibold mt-2">{file ? file.name : 'Drop a PDF here or click to choose'}</div>
                <div className="small text-secondary">{file ? `${(file.size / 1024 / 1024).toFixed(2)} MB` : 'Max 20 MB, text-based PDFs'}</div>
              </div>
              <input ref={fileRef} type="file" accept="application/pdf,.pdf" className="d-none" onChange={(e) => pick(e.target.files[0])} />

              <div className="mt-3">
                <label className="form-label small fw-semibold">Title (optional)</label>
                <input className="form-control" value={title} maxLength={300} onChange={(e) => setTitle(e.target.value)}
                  placeholder="Taken from the PDF if empty" />
              </div>
              <div className="mt-2">
                <label className="form-label small fw-semibold">Category (optional)</label>
                <input className="form-control" value={category} maxLength={100} onChange={(e) => setCategory(e.target.value)}
                  placeholder="e.g. Thesis literature" />
              </div>

              {busy && (
                <div className="mt-3">
                  <div className="progress" style={{ height: 6 }}>
                    <div className="progress-bar progress-bar-striped progress-bar-animated" style={{ width: `${Math.max(progress, 5)}%` }} />
                  </div>
                  <div className="small text-secondary mt-1">
                    {progress < 100 ? `Uploading ${progress}%` : 'Extracting text and analysing - this can take up to a minute...'}
                  </div>
                </div>
              )}
              <BusyButton busy={busy} className="btn btn-primary w-100 mt-3" onClick={submit}>
                <i className="bi bi-magic me-2" />Extract and analyse
              </BusyButton>
              <div className="small text-secondary mt-3">
                <i className="bi bi-shield-lock me-1" />
                Text inside documents is treated as data only. Hidden instructions are detected, neutralised and never executed.
              </div>
            </div>
          </div>
        </div>

        <div className="col-lg-7">
          <ErrorAlert error={error} />
          {result ? (
            <div className="card">
              <div className="card-header-clean">{result.paper.title}</div>
              <div className="card-body"><AnalysisView analysis={result.analysis} /></div>
            </div>
          ) : (
            !error && <EmptyState icon="bi-file-earmark-text" title="No analysis yet" text="The summary, objectives, methodology, findings, limitations and keywords will appear here." />
          )}
        </div>
      </div>

      <h5 className="fw-semibold mt-5 mb-3">Previous analyses</h5>
      {history.loading && !history.data && <Loader />}
      <ErrorAlert error={history.error} onRetry={history.reload} />
      {history.data?.length === 0 && <div className="text-secondary small">No analyses stored yet.</div>}
      <div className="accordion" id="analyses">
        {history.data?.map((a) => (
          <div className="accordion-item" key={a.id}>
            <h2 className="accordion-header">
              <button type="button" className={`accordion-button ${openId === a.id ? '' : 'collapsed'}`}
                onClick={() => setOpenId(openId === a.id ? null : a.id)}>
                <span className="me-auto">{a.paperTitle}</span>
                <span className="small text-secondary ms-3">{fmtDateTime(a.createdAt)}</span>
              </button>
            </h2>
            {openId === a.id && <div className="accordion-body"><AnalysisView analysis={a} /></div>}
          </div>
        ))}
      </div>
    </>
  );
}

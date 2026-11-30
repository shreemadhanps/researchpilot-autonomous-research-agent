import { useState } from 'react';
import useFetch from '../hooks/useFetch';
import {
  analysePaper, deletePaper, getPaper, getPaperCategories, listPapers, updatePaperCategory,
} from '../services/paperService';
import { errorMessage } from '../services/api';
import { useToast } from '../components/ToastProvider';
import AnalysisView from '../components/AnalysisView';
import { BusyButton, EmptyState, ErrorAlert, Loader, Modal, PageHeader } from '../components/Common';
import { fmtDate, truncate } from '../utils/format';

export default function ResearchLibrary() {
  const toast = useToast();
  const [search, setSearch] = useState('');
  const [category, setCategory] = useState('');
  const [analysed, setAnalysed] = useState('');
  const [source, setSource] = useState('');
  const papers = useFetch(() => listPapers({ search, category, analysed, source }), [search, category, analysed, source]);
  const categories = useFetch(getPaperCategories, []);

  const [detail, setDetail] = useState(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [busy, setBusy] = useState(false);
  const [newCategory, setNewCategory] = useState('');

  const open = async (id) => {
    setDetailLoading(true);
    setDetail({ loading: true });
    try {
      const d = await getPaper(id);
      setDetail(d);
      setNewCategory(d.paper.userCategory || '');
    } catch (err) {
      toast('error', errorMessage(err));
      setDetail(null);
    } finally {
      setDetailLoading(false);
    }
  };

  const runAnalysis = async () => {
    setBusy(true);
    try {
      const analysis = await analysePaper(detail.paper.id);
      setDetail((d) => ({ ...d, analysis, paper: { ...d.paper, analysed: true } }));
      toast('success', `Analysed by ${analysis.analysedBy}`);
      papers.reload(true);
    } catch (err) {
      toast('error', errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const saveCategory = async () => {
    try {
      const p = await updatePaperCategory(detail.paper.id, newCategory);
      setDetail((d) => ({ ...d, paper: p }));
      toast('success', 'Category updated');
      papers.reload(true);
      categories.reload(true);
    } catch (err) {
      toast('error', errorMessage(err));
    }
  };

  const remove = async (p) => {
    if (!window.confirm(`Delete "${p.title}" and its analysis?\nYour notes about it are kept.`)) return;
    try {
      await deletePaper(p.id);
      toast('success', 'Paper deleted');
      setDetail(null);
      papers.reload(true);
    } catch (err) {
      toast('error', errorMessage(err));
    }
  };

  return (
    <>
      <PageHeader icon="bi-collection" title="Research Library" subtitle={`${papers.data?.length ?? 0} saved papers`} />

      <div className="card mb-3">
        <div className="card-body row g-2">
          <div className="col-md-5">
            <input className="form-control" placeholder="Search title, author, abstract, arXiv id..." value={search}
              onChange={(e) => setSearch(e.target.value)} />
          </div>
          <div className="col-6 col-md-3">
            <select className="form-select" value={category} onChange={(e) => setCategory(e.target.value)}>
              <option value="">All categories</option>
              {categories.data?.map((c) => <option key={c}>{c}</option>)}
            </select>
          </div>
          <div className="col-6 col-md-2">
            <select className="form-select" value={analysed} onChange={(e) => setAnalysed(e.target.value)}>
              <option value="">Any status</option>
              <option value="true">Analysed</option>
              <option value="false">Not analysed</option>
            </select>
          </div>
          <div className="col-md-2">
            <select className="form-select" value={source} onChange={(e) => setSource(e.target.value)}>
              <option value="">All sources</option>
              <option value="ARXIV">arXiv</option>
              <option value="UPLOAD">Uploaded PDF</option>
            </select>
          </div>
        </div>
      </div>

      <ErrorAlert error={papers.error} onRetry={papers.reload} />
      {papers.loading && !papers.data && <Loader />}
      {papers.data?.length === 0 && (
        <EmptyState icon="bi-bookmark" title="Your library is empty" text="Save papers from Research Discovery, upload a PDF, or let the agent fill it." />
      )}

      <div className="row g-3">
        {papers.data?.map((p) => (
          <div className="col-md-6 col-xl-4" key={p.id}>
            <div className="card paper-card h-100" role="button" onClick={() => open(p.id)}>
              <div className="card-body d-flex flex-column">
                <div className="d-flex gap-2 mb-2 flex-wrap">
                  <span className={`badge ${p.source === 'UPLOAD' ? 'text-bg-dark' : 'text-bg-light border'}`}>
                    {p.source === 'UPLOAD' ? 'PDF upload' : 'arXiv'}
                  </span>
                  {p.userCategory && <span className="badge text-bg-light border">{p.userCategory}</span>}
                  {p.analysed ? <span className="badge badge-ai">analysed</span> : <span className="badge text-bg-secondary">not analysed</span>}
                </div>
                <h6 className="fw-semibold">{truncate(p.title, 110)}</h6>
                <div className="small text-secondary mb-2">{truncate(p.authors, 80)}</div>
                <p className="small text-secondary flex-grow-1 mb-2">{truncate(p.abstractText, 160)}</p>
                <div className="small text-muted d-flex justify-content-between">
                  <span>{fmtDate(p.publishedDate || p.savedAt)}</span>
                  {p.topicName && <span><i className="bi bi-robot me-1" />{truncate(p.topicName, 24)}</span>}
                </div>
              </div>
            </div>
          </div>
        ))}
      </div>

      <Modal
        show={!!detail}
        size="xl"
        title={detail?.paper?.title || 'Loading...'}
        onClose={() => setDetail(null)}
        footer={detail?.paper && (
          <>
            <button type="button" className="btn btn-outline-danger me-auto" onClick={() => remove(detail.paper)}>
              <i className="bi bi-trash me-1" />Delete
            </button>
            {detail.paper.pdfUrl && <a className="btn btn-outline-secondary" href={detail.paper.pdfUrl} target="_blank" rel="noreferrer">Open PDF</a>}
            <BusyButton busy={busy} className="btn btn-primary" onClick={runAnalysis}>
              <i className="bi bi-stars me-1" />{detail.analysis ? 'Re-analyse' : 'Analyse now'}
            </BusyButton>
          </>
        )}
      >
        {detailLoading || detail?.loading ? <Loader /> : detail?.paper && (
          <>
            <div className="small text-secondary mb-2">
              {detail.paper.authors} &middot; {fmtDate(detail.paper.publishedDate)} &middot; {detail.paper.externalId}
            </div>
            <div className="input-group input-group-sm mb-3" style={{ maxWidth: 420 }}>
              <span className="input-group-text">Category</span>
              <input className="form-control" value={newCategory} maxLength={100} onChange={(e) => setNewCategory(e.target.value)} />
              <button type="button" className="btn btn-outline-primary" onClick={saveCategory}>Save</button>
            </div>
            <h6 className="fw-semibold">Abstract</h6>
            <p className="small">{detail.paper.abstractText}</p>
            <hr />
            <h6 className="fw-semibold mb-3">AI summary and analysis</h6>
            {detail.analysis ? <AnalysisView analysis={detail.analysis} /> : (
              <div className="text-secondary small">Not analysed yet. Click "Analyse now".</div>
            )}
            {detail.notes?.length > 0 && (
              <>
                <hr />
                <h6 className="fw-semibold">Linked notes</h6>
                {detail.notes.map((n) => (
                  <div key={n.id} className="small border rounded p-2 mb-2"><b>{n.title}</b><div className="text-secondary">{truncate(n.content, 200)}</div></div>
                ))}
              </>
            )}
          </>
        )}
      </Modal>
    </>
  );
}

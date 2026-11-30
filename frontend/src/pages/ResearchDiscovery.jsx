import { useMemo, useState } from 'react';
import { searchArxiv, savePaper } from '../services/paperService';
import { errorMessage } from '../services/api';
import { useToast } from '../components/ToastProvider';
import { BusyButton, EmptyState, ErrorAlert, PageHeader } from '../components/Common';
import { fmtDate, truncate } from '../utils/format';

export default function ResearchDiscovery() {
  const toast = useToast();
  const [query, setQuery] = useState('');
  const [max, setMax] = useState(10);
  const [sortBy, setSortBy] = useState('relevance');
  const [results, setResults] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const [savingId, setSavingId] = useState(null);
  const [expanded, setExpanded] = useState({});
  // client-side filters
  const [filterText, setFilterText] = useState('');
  const [filterCategory, setFilterCategory] = useState('');
  const [fromDate, setFromDate] = useState('');
  const [hideSaved, setHideSaved] = useState(false);

  const search = async (e) => {
    e?.preventDefault();
    if (query.trim().length < 2) {
      toast('warning', 'Please type a research topic first');
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const data = await searchArxiv(query.trim(), max, sortBy);
      setResults(data);
      setFilterCategory('');
      toast('info', `${data.length} papers fetched from arXiv`);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  const save = async (p) => {
    setSavingId(p.externalId);
    try {
      await savePaper({
        externalId: p.externalId, title: p.title, authors: p.authors, abstractText: p.abstractText,
        publishedDate: p.publishedDate, pdfUrl: p.pdfUrl, absUrl: p.absUrl, primaryCategory: p.primaryCategory,
      });
      setResults((rs) => rs.map((r) => (r.externalId === p.externalId ? { ...r, alreadySaved: true } : r)));
      toast('success', 'Saved to your research library');
    } catch (err) {
      if (err.response?.status === 409) {
        setResults((rs) => rs.map((r) => (r.externalId === p.externalId ? { ...r, alreadySaved: true } : r)));
        toast('warning', 'Duplicate: this paper is already in your library');
      } else toast('error', errorMessage(err));
    } finally {
      setSavingId(null);
    }
  };

  const categories = useMemo(
    () => [...new Set((results || []).map((r) => r.primaryCategory).filter(Boolean))].sort(),
    [results],
  );

  const visible = (results || []).filter((r) => {
    const t = filterText.toLowerCase();
    if (t && !(`${r.title} ${r.authors} ${r.abstractText}`.toLowerCase().includes(t))) return false;
    if (filterCategory && r.primaryCategory !== filterCategory) return false;
    if (fromDate && r.publishedDate && r.publishedDate < fromDate) return false;
    if (hideSaved && r.alreadySaved) return false;
    return true;
  });

  return (
    <>
      <PageHeader icon="bi-search" title="Research Discovery" subtitle="Live search of real papers on arXiv" />

      <form className="card mb-4" onSubmit={search}>
        <div className="card-body row g-2 align-items-end">
          <div className="col-md-6">
            <label className="form-label small fw-semibold">Research topic</label>
            <div className="input-group">
              <span className="input-group-text bg-white"><i className="bi bi-search" /></span>
              <input className="form-control" placeholder="e.g. retrieval augmented generation" value={query}
                onChange={(e) => setQuery(e.target.value)} maxLength={200} />
            </div>
          </div>
          <div className="col-6 col-md-2">
            <label className="form-label small fw-semibold">Results</label>
            <select className="form-select" value={max} onChange={(e) => setMax(Number(e.target.value))}>
              {[5, 10, 20, 30].map((n) => <option key={n} value={n}>{n}</option>)}
            </select>
          </div>
          <div className="col-6 col-md-2">
            <label className="form-label small fw-semibold">Sort by</label>
            <select className="form-select" value={sortBy} onChange={(e) => setSortBy(e.target.value)}>
              <option value="relevance">Relevance</option>
              <option value="submittedDate">Newest</option>
              <option value="lastUpdatedDate">Last updated</option>
            </select>
          </div>
          <div className="col-md-2 d-grid">
            <BusyButton busy={loading} type="submit" className="btn btn-primary" onClick={search}>Search arXiv</BusyButton>
          </div>
        </div>
      </form>

      <ErrorAlert error={error} onRetry={search} />

      {results && (
        <div className="card mb-3">
          <div className="card-body row g-2 align-items-center">
            <div className="col-md-4">
              <input className="form-control form-control-sm" placeholder="Filter results by keyword..." value={filterText}
                onChange={(e) => setFilterText(e.target.value)} />
            </div>
            <div className="col-md-3">
              <select className="form-select form-select-sm" value={filterCategory} onChange={(e) => setFilterCategory(e.target.value)}>
                <option value="">All categories</option>
                {categories.map((c) => <option key={c}>{c}</option>)}
              </select>
            </div>
            <div className="col-md-3">
              <div className="input-group input-group-sm">
                <span className="input-group-text">From</span>
                <input type="date" className="form-control" value={fromDate} onChange={(e) => setFromDate(e.target.value)} />
              </div>
            </div>
            <div className="col-md-2 form-check form-switch ms-2">
              <input className="form-check-input" type="checkbox" id="hideSaved" checked={hideSaved} onChange={(e) => setHideSaved(e.target.checked)} />
              <label className="form-check-label small" htmlFor="hideSaved">Hide saved</label>
            </div>
          </div>
        </div>
      )}

      {results && visible.length === 0 && (
        <EmptyState icon="bi-funnel" title="No matching papers" text="Try another topic or relax the filters." />
      )}
      {!results && !loading && (
        <EmptyState icon="bi-globe2" title="Discover research papers" text="Type a topic and the app will query the arXiv API in real time." />
      )}

      <div className="row g-3">
        {visible.map((p) => (
          <div className="col-12" key={p.externalId}>
            <div className="card paper-card">
              <div className="card-body">
                <div className="d-flex justify-content-between gap-3">
                  <div>
                    <h6 className="fw-semibold mb-1">{p.title}</h6>
                    <div className="small text-secondary mb-2">
                      {truncate(p.authors, 140)} &middot; {fmtDate(p.publishedDate)}
                      {p.primaryCategory && <span className="badge text-bg-light border ms-2">{p.primaryCategory}</span>}
                      <span className="ms-2 text-muted">arXiv:{p.externalId}</span>
                    </div>
                  </div>
                  <div className="d-flex flex-column gap-2 flex-shrink-0">
                    {p.alreadySaved ? (
                      <span className="btn btn-sm btn-success disabled"><i className="bi bi-check2 me-1" />Saved</span>
                    ) : (
                      <BusyButton busy={savingId === p.externalId} className="btn btn-sm btn-primary" onClick={() => save(p)}>
                        <i className="bi bi-bookmark-plus me-1" />Save
                      </BusyButton>
                    )}
                    {p.pdfUrl && <a className="btn btn-sm btn-outline-secondary" href={p.pdfUrl} target="_blank" rel="noreferrer">PDF</a>}
                  </div>
                </div>
                <p className="small mb-1">{expanded[p.externalId] ? p.abstractText : truncate(p.abstractText, 320)}</p>
                {p.abstractText?.length > 320 && (
                  <button type="button" className="btn btn-link btn-sm p-0"
                    onClick={() => setExpanded((x) => ({ ...x, [p.externalId]: !x[p.externalId] }))}>
                    {expanded[p.externalId] ? 'Show less' : 'Read full abstract'}
                  </button>
                )}
              </div>
            </div>
          </div>
        ))}
      </div>
    </>
  );
}

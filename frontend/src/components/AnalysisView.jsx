const SECTIONS = [
  { key: 'objectives', label: 'Research objectives', icon: 'bi-bullseye', tone: 'indigo' },
  { key: 'methodology', label: 'Methodology', icon: 'bi-diagram-3', tone: 'cyan' },
  { key: 'findings', label: 'Key findings', icon: 'bi-lightbulb', tone: 'emerald' },
  { key: 'limitations', label: 'Limitations', icon: 'bi-exclamation-diamond', tone: 'amber' },
];

function Lines({ text }) {
  return (
    <ul className="analysis-lines mb-0">
      {String(text || '')
        .split('\n')
        .map((l) => l.trim())
        .filter(Boolean)
        .map((l, i) => (
          <li key={i}>{l.replace(/^- /, '')}</li>
        ))}
    </ul>
  );
}

/** Shows a stored paper analysis: summary, 4 sections, keywords, and safety info. */
export default function AnalysisView({ analysis }) {
  if (!analysis) return null;
  const isLocal = analysis.analysedBy === 'local-heuristic';
  return (
    <div className="analysis-view">
      <div className="d-flex flex-wrap gap-2 mb-3">
        <span className={`badge ${isLocal ? 'text-bg-secondary' : 'badge-ai'}`}>
          <i className={`bi ${isLocal ? 'bi-cpu' : 'bi-stars'} me-1`} />
          {isLocal ? 'Offline heuristic analysis (no AI)' : `AI: ${analysis.analysedBy}`}
        </span>
        <span className="badge text-bg-light border">Based on {analysis.basedOn === 'FULL_TEXT' ? 'full text' : 'abstract'}</span>
        {analysis.injectionWarnings > 0 && (
          <span className="badge text-bg-warning">
            <i className="bi bi-shield-exclamation me-1" />
            {analysis.injectionWarnings} suspicious instruction(s) neutralised
          </span>
        )}
      </div>

      <div className="summary-box mb-3">
        <div className="small text-uppercase fw-semibold text-secondary mb-1">Summary</div>
        <div>{analysis.summary}</div>
      </div>

      <div className="row g-3">
        {SECTIONS.map((s) => (
          <div className="col-md-6" key={s.key}>
            <div className={`section-card tone-border-${s.tone} h-100`}>
              <div className="fw-semibold mb-2">
                <i className={`bi ${s.icon} me-2 tone-text-${s.tone}`} />
                {s.label}
              </div>
              <Lines text={analysis[s.key]} />
            </div>
          </div>
        ))}
      </div>

      {analysis.keywords?.length > 0 && (
        <div className="mt-3 d-flex flex-wrap gap-2">
          {analysis.keywords.map((k) => (
            <span key={k} className="keyword-chip">
              #{k}
            </span>
          ))}
        </div>
      )}
    </div>
  );
}

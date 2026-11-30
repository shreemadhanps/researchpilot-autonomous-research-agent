/**
 * Renders the simple Markdown used by reports (#, ##, ###, "- " bullets, **bold**).
 * It builds React elements - no innerHTML - so text coming from papers can never inject HTML.
 */
function inline(text, keyBase) {
  const parts = text.split(/(\*\*[^*]+\*\*)/g);
  return parts.map((p, i) =>
    p.startsWith('**') && p.endsWith('**') ? <strong key={`${keyBase}-${i}`}>{p.slice(2, -2)}</strong> : p,
  );
}

export default function MarkdownLite({ text }) {
  if (!text) return null;
  const lines = text.split('\n');
  const out = [];
  let bullets = [];

  const flush = (key) => {
    if (bullets.length) {
      out.push(
        <ul key={`ul-${key}`} className="md-list">
          {bullets}
        </ul>,
      );
      bullets = [];
    }
  };

  lines.forEach((line, i) => {
    if (line.startsWith('- ')) {
      bullets.push(<li key={i}>{inline(line.slice(2), i)}</li>);
      return;
    }
    flush(i);
    if (line.startsWith('### ')) out.push(<h6 key={i} className="md-h3">{inline(line.slice(4), i)}</h6>);
    else if (line.startsWith('## ')) out.push(<h5 key={i} className="md-h2">{inline(line.slice(3), i)}</h5>);
    else if (line.startsWith('# ')) out.push(<h4 key={i} className="md-h1">{inline(line.slice(2), i)}</h4>);
    else if (line.trim()) out.push(<p key={i} className="mb-1">{inline(line, i)}</p>);
  });
  flush('end');
  return <div className="markdown-lite">{out}</div>;
}

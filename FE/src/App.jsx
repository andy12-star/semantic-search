import { useEffect, useState } from 'react';

const API_BASE = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8081/api';

function App() {
  const [query, setQuery] = useState('');
  const [results, setResults] = useState([]);
  const [docs, setDocs] = useState([]);
  const [file, setFile] = useState(null);
  const [message, setMessage] = useState('');
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    loadDocs();
  }, []);

  async function loadDocs() {
    try {
      const response = await fetch(`${API_BASE}/docs`);
      if (!response.ok) {
        throw new Error('Nu se poate incarca lista de documente');
      }
      const data = await response.json();
      setDocs(data);
    } catch (error) {
      setMessage(error.message);
    }
  }

  async function searchDocs(event) {
    event.preventDefault();
    setLoading(true);
    setMessage('');
    setResults([]);

    try {
      const response = await fetch(`${API_BASE}/search`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ query }),
      });
      if (!response.ok) {
        throw new Error('Cererea de cautare a esuat');
      }
      const data = await response.json();
      setResults(data);
      if (!Array.isArray(data) || data.length === 0) {
        setMessage('Nu au fost gasite rezultate pentru aceasta cautare.');
      }
    } catch (error) {
      setMessage(error.message);
    } finally {
      setLoading(false);
    }
  }

  const highlightText = (text, query) => {
    if (!query || !text) return text;

    const words = query.split(/\s+/)
      .filter(word => word.length > 2)
      .map(word => word.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'));

    if (words.length === 0) return text;

    const pattern = new RegExp(`(${words.join('|')})`, 'gi');
    const parts = text.split(pattern);

    return parts.map((part, i) =>
      pattern.test(part) ? <mark key={i} className="highlight">{part}</mark> : part
    );
  };

  async function uploadDoc(event) {
    event.preventDefault();
    if (!file) return;

    setLoading(true);
    setMessage('');

    const formData = new FormData();
    formData.append('file', file);

    try {
      const response = await fetch(`${API_BASE}/docs/upload`, {
        method: 'POST',
        body: formData,
      });
      if (!response.ok) {
        throw new Error('Incarcarea documentului a esuat');
      }
      setFile(null);
      // Reset the file input
      event.target.reset();
      setMessage('Document incarcat cu succes!');
      loadDocs();
    } catch (error) {
      setMessage(error.message);
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="app-container">
      <header>
        <h1>Semantic Search</h1>
      </header>

      <section className="card">
        <h2>Cauta documente</h2>
        <form onSubmit={searchDocs} className="form-grid">
          <input
            type="text"
            placeholder="Introduceti o intrebare sau un cuvant cheie"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
          />
          <button type="submit" disabled={loading || !query.trim()}>
            {loading ? 'Cautare...' : 'Cauta'}
          </button>
        </form>
      </section>

      {message && (
        <section className="status-card">
          <p>{message}</p>
        </section>
      )}

      <section className="card grid-two">
        <div>
          <h2>Rezultate cautare</h2>
          {results.length === 0 ? (
            <p>Fa o cautare pentru a vedea rezultatele aici.</p>
          ) : (
            results.map((doc) => (
              <article className="result-card" key={doc.documentId}>
                <div className="result-header">
                  <div>
                    <strong>{doc.fileName}</strong>
                    <p className="meta">
                      {doc.pdfTitle && doc.pdfTitle !== 'Titlu necunoscut' && <span>{doc.pdfTitle}</span>}
                      {doc.pdfAuthor && doc.pdfAuthor !== 'Autor necunoscut' && (
                        <>
                          {doc.pdfTitle && doc.pdfTitle !== 'Titlu necunoscut' && ' • '}
                          <span>{doc.pdfAuthor}</span>
                        </>
                      )}
                    </p>
                  </div>
                  <div className="score-badge">
                    Scor: {(doc.bestScore * 100).toFixed(1)}%
                  </div>
                </div>
                <p>{doc.sourceType} {doc.bestPageNumber ? `• Pagina: ${doc.bestPageNumber}` : ''}</p>
                <p className="meta">Fragmente gasite: {doc.matchedPieceCount}</p>
                {doc.topPieces?.length > 0 && (
                  <details>
                    <summary>Vezi fragmente gasite</summary>
                    <div className="pieces-list">
                      {doc.topPieces.map((piece) => (
                        <div key={piece.pieceId} className="piece-card">
                          <div className="piece-header">
                            <span className={`badge ${piece.matchType === 'KEYWORD' ? 'badge-keyword' : 'badge-semantic'}`}>
                              {piece.matchType === 'KEYWORD' ? 'Cuvant cheie' : 'Semantic'}
                            </span>
                            <div className="piece-meta">
                              {piece.pageNumber && <span className="meta">Pagina: {piece.pageNumber} • </span>}
                              <span className="score-text">Scor: {(piece.combinedScore * 100).toFixed(1)}%</span>
                            </div>
                          </div>
                          <p>{highlightText(piece.content, query)}</p>
                        </div>
                      ))}
                    </div>
                  </details>
                )}
              </article>
            ))
          )}
        </div>

        <div>
          <h2>Incarca un document</h2>
          <form onSubmit={uploadDoc} className="form-grid">
            <input
              type="file"
              accept=".pdf,.txt,.doc,.docx"
              onChange={(event) => setFile(event.target.files[0])}
            />
            <button type="submit" disabled={!file || loading}>
              {loading ? 'Se incarca...' : 'Incarca'}
            </button>
          </form>
        </div>
      </section>

      <section className="card">
        <div className="section-header">
          <h2>Documente incarcate</h2>
          <button type="button" onClick={loadDocs}>Reincarca</button>
        </div>
        <div className="docs-list">
          {docs.length === 0 ? (
            <p>Niciun document incarcat.</p>
          ) : (
            docs.map((doc) => (
              <article className="doc-card" key={doc.id}>
                <div>
                  <strong>{doc.fileName}</strong>
                  <p className="meta">{doc.sourceType} • incarcat la {new Date(doc.uploadedAt).toLocaleString()}</p>
                </div>
                <div className="meta">Pagini: {doc.pieceCount}</div>
              </article>
            ))
          )}
        </div>
      </section>
    </div>
  );
}

export default App;

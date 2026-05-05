import { useEffect, useState } from 'react';

const API_BASE = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8081/api';

function App() {
  const [query, setQuery] = useState('');
  const [results, setResults] = useState([]);
  const [docs, setDocs] = useState([]);
  const [upload, setUpload] = useState({ fileName: '', sourceType: 'PDF', content: '' });
  const [message, setMessage] = useState('');
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    loadDocs();
  }, []);

  async function loadDocs() {
    try {
      const response = await fetch(`${API_BASE}/docs`);
      if (!response.ok) {
        throw new Error('Nu se poate încărca lista de documente');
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
        throw new Error('Cererea de căutare a eșuat');
      }
      const data = await response.json();
      setResults(data);
      if (!Array.isArray(data) || data.length === 0) {
        setMessage('Nu au fost găsite rezultate pentru această căutare.');
      }
    } catch (error) {
      setMessage(error.message);
    } finally {
      setLoading(false);
    }
  }

  async function uploadDoc(event) {
    event.preventDefault();
    setMessage('');

    try {
      const response = await fetch(`${API_BASE}/docs/upload`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(upload),
      });
      if (!response.ok) {
        throw new Error('Încărcarea documentului a eșuat');
      }
      setUpload({ fileName: '', sourceType: 'PDF', content: '' });
      setMessage('Document încărcat cu succes!');
      loadDocs();
    } catch (error) {
      setMessage(error.message);
    }
  }

  return (
    <div className="app-container">
      <header>
        <h1>Semantic Search</h1>
        <p>Un frontend simplu pentru căutare semantică de documente.</p>
      </header>

      <section className="card">
        <h2>Caută documente</h2>
        <form onSubmit={searchDocs} className="form-grid">
          <input
            type="text"
            placeholder="Introduceți o întrebare sau un cuvânt cheie"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
          />
          <button type="submit" disabled={loading || !query.trim()}>
            {loading ? 'Căutare...' : 'Caută'}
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
          <h2>Rezultate căutare</h2>
          {results.length === 0 ? (
            <p>Românește: fă o căutare pentru a vedea rezultatele aici.</p>
          ) : (
            results.map((doc) => (
              <article className="result-card" key={doc.documentId}>
                <div className="result-header">
                  <div>
                    <strong>{doc.fileName}</strong>
                    <p className="meta">{doc.pdfTitle || 'Titlu necunoscut'} • {doc.pdfAuthor || 'Autor necunoscut'}</p>
                  </div>
                  <div className="score">Scor: {doc.bestScore?.toFixed(2) ?? '-'}</div>
                </div>
                <p>{doc.sourceType} • Pagina cea mai bună: {doc.bestPageNumber ?? '-'}</p>
                <p className="meta">Piese potrivite: {doc.matchedPieceCount}</p>
                {doc.topPieces?.length > 0 && (
                  <details>
                    <summary>Vezi fragmente potrivite</summary>
                    <div className="pieces-list">
                      {doc.topPieces.map((piece) => (
                        <div key={piece.pieceId} className="piece-card">
                          <p>{piece.highlightedContent || piece.content}</p>
                          <p className="meta">Scor semantic: {piece.semanticScore?.toFixed(2) ?? '-'} • {piece.matchType}</p>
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
          <h2>Încarcă un document</h2>
          <form onSubmit={uploadDoc} className="form-grid">
            <input
              type="text"
              placeholder="Nume fișier"
              value={upload.fileName}
              onChange={(event) => setUpload({ ...upload, fileName: event.target.value })}
            />
            <select
              value={upload.sourceType}
              onChange={(event) => setUpload({ ...upload, sourceType: event.target.value })}
            >
              <option>PDF</option>
              <option>TEXT</option>
              <option>DOC</option>
            </select>
            <textarea
              placeholder="Conținutul documentului..."
              value={upload.content}
              onChange={(event) => setUpload({ ...upload, content: event.target.value })}
            />
            <button type="submit" disabled={!upload.fileName.trim() || !upload.content.trim()}>
              Încarcă
            </button>
          </form>
        </div>
      </section>

      <section className="card">
        <div className="section-header">
          <h2>Documente încărcate</h2>
          <button type="button" onClick={loadDocs}>Reîncarcă</button>
        </div>
        <div className="docs-list">
          {docs.length === 0 ? (
            <p>Niciun document încărcat.</p>
          ) : (
            docs.map((doc) => (
              <article className="doc-card" key={doc.id}>
                <div>
                  <strong>{doc.fileName}</strong>
                  <p className="meta">{doc.sourceType} • încărcat la {new Date(doc.uploadedAt).toLocaleString()}</p>
                </div>
                <div className="meta">Piese: {doc.pieceCount}</div>
              </article>
            ))
          )}
        </div>
      </section>
    </div>
  );
}

export default App;

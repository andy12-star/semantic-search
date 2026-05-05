import { useEffect, useState } from 'react';

const API_BASE = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8081/api';

function App() {
  const [query, setQuery] = useState('');
  const [selectedDocId, setSelectedDocId] = useState('');
  const [searchMode, setSearchMode] = useState('HYBRID');
  const [results, setResults] = useState([]);
  const [docs, setDocs] = useState([]);
  const [file, setFile] = useState(null);
  const [message, setMessage] = useState('');
  const [loading, setLoading] = useState(false);
  const [activeTab, setActiveTab] = useState('search'); // 'search' or 'docs'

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

  async function deleteDoc(id) {
    if (!window.confirm('Sigur doriti sa stergeti acest document?')) return;
    
    setLoading(true);
    try {
      const response = await fetch(`${API_BASE}/docs/${id}`, {
        method: 'DELETE',
      });
      if (!response.ok) {
        throw new Error('Stergerea documentului a esuat');
      }
      setMessage('Document sters cu succes!');
      loadDocs();
      if (selectedDocId === id.toString()) setSelectedDocId('');
    } catch (error) {
      setMessage(error.message);
    } finally {
      setLoading(false);
    }
  }

  async function searchDocs(event) {
    event.preventDefault();
    setLoading(true);
    setMessage('');
    setResults([]);

    try {
      const payload = { query, searchMode };
      if (selectedDocId) {
        payload.docId = parseInt(selectedDocId);
      }

      const response = await fetch(`${API_BASE}/search`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload),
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
      .filter(word => word.length > 1)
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

  const getStats = (topPieces) => {
    const semantic = topPieces.filter(p => p.matchType === 'SEMANTIC').length;
    const keyword = topPieces.filter(p => p.matchType === 'KEYWORD').length;
    return { semantic, keyword };
  };

  return (
    <div className="app-container">
      <header>
        <h1>Semantic Search</h1>
        <nav className="tabs">
          <button 
            className={activeTab === 'search' ? 'active' : ''} 
            onClick={() => setActiveTab('search')}
          >
            Căutare
          </button>
          <button 
            className={activeTab === 'docs' ? 'active' : ''} 
            onClick={() => setActiveTab('docs')}
          >
            Management Documente
          </button>
        </nav>
      </header>

      {message && (
        <section className="status-card">
          <p>{message} <button onClick={() => setMessage('')} className="close-btn">×</button></p>
        </section>
      )}

      {activeTab === 'search' && (
        <>
          <section className="card">
            <h2>Configurare Căutare</h2>
            <form onSubmit={searchDocs} className="search-form">
              <div className="form-group">
                <label>Întrebare / Cuvinte cheie:</label>
                <input
                  type="text"
                  placeholder="Introduceti o intrebare sau un cuvant cheie"
                  value={query}
                  onChange={(event) => setQuery(event.target.value)}
                />
              </div>
              
              <div className="form-grid">
                <div className="form-group">
                  <label>Document specific:</label>
                  <select 
                    value={selectedDocId} 
                    onChange={(e) => setSelectedDocId(e.target.value)}
                    className="doc-select"
                  >
                    <option value="">Toate documentele</option>
                    {docs.map(doc => (
                      <option key={doc.id} value={doc.id}>{doc.fileName}</option>
                    ))}
                  </select>
                </div>
                <div className="form-group">
                  <label>Mod Căutare:</label>
                  <div className="radio-group">
                    <label>
                      <input 
                        type="radio" 
                        value="HYBRID" 
                        checked={searchMode === 'HYBRID'} 
                        onChange={(e) => setSearchMode(e.target.value)} 
                      /> Hybrid
                    </label>
                    <label>
                      <input 
                        type="radio" 
                        value="SEMANTIC" 
                        checked={searchMode === 'SEMANTIC'} 
                        onChange={(e) => setSearchMode(e.target.value)} 
                      /> Semantic
                    </label>
                    <label>
                      <input 
                        type="radio" 
                        value="KEYWORD" 
                        checked={searchMode === 'KEYWORD'} 
                        onChange={(e) => setSearchMode(e.target.value)} 
                      /> Keyword
                    </label>
                  </div>
                </div>
              </div>

              <button type="submit" disabled={loading || !query.trim()}>
                {loading ? 'Cautare...' : 'Cauta'}
              </button>
            </form>
          </section>

          <section className="card">
            <h2>Rezultate cautare</h2>
            {results.length === 0 ? (
              <p>Fa o cautare pentru a vedea rezultatele aici.</p>
            ) : (
              results.map((doc) => {
                const stats = getStats(doc.topPieces || []);
                return (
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
                        Scor max: {(doc.bestScore * 100).toFixed(1)}%
                      </div>
                    </div>
                    
                    <div className="tech-details">
                      <span className="tech-badge">Matches: {doc.matchedPieceCount}</span>
                      <span className="tech-badge semantic">Semantic: {stats.semantic}</span>
                      <span className="tech-badge keyword">Keyword: {stats.keyword}</span>
                      <span className="tech-badge">Avg Score: {(doc.averageScore * 100).toFixed(1)}%</span>
                    </div>

                    <p>{doc.sourceType} {doc.bestPageNumber ? `• Pagina: ${doc.bestPageNumber}` : ''}</p>
                    
                    {doc.topPieces?.length > 0 && (
                      <details>
                        <summary>Vezi detalii tehnice fragmente</summary>
                        <div className="pieces-list">
                          {doc.topPieces.map((piece) => (
                            <div key={piece.pieceId} className="piece-card">
                              <div className="piece-header">
                                <span className={`badge ${piece.matchType === 'KEYWORD' ? 'badge-keyword' : 'badge-semantic'}`}>
                                  {piece.matchType === 'KEYWORD' ? 'Cuvânt cheie' : 'Semantic'}
                                </span>
                                <div className="piece-meta">
                                  {piece.pageNumber && <span className="meta">Pagina: {piece.pageNumber} • </span>}
                                  <span className="score-text">Score: {(piece.combinedScore * 100).toFixed(1)}%</span>
                                </div>
                              </div>
                              <p className="piece-content">{highlightText(piece.content, query)}</p>
                              <div className="piece-footer">
                                <small>Index fragment: {piece.chunkIndex}</small>
                              </div>
                            </div>
                          ))}
                        </div>
                      </details>
                    )}
                  </article>
                );
              })
            )}
          </section>
        </>
      )}

      {activeTab === 'docs' && (
        <>
          <section className="card">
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
          </section>

          <section className="card">
            <div className="section-header">
              <h2>Documente incarcate</h2>
              <button type="button" onClick={loadDocs} className="btn-secondary">Reincarca</button>
            </div>
            <div className="docs-list">
              {docs.length === 0 ? (
                <p>Niciun document incarcat.</p>
              ) : (
                docs.map((doc) => (
                  <article className="doc-card" key={doc.id}>
                    <div className="doc-info">
                      <strong>{doc.fileName}</strong>
                      <p className="meta">{doc.sourceType} • incarcat la {new Date(doc.uploadedAt).toLocaleString()}</p>
                      <div className="meta">Fragmente vectorizate: {doc.pieceCount}</div>
                    </div>
                    <button 
                      className="delete-btn" 
                      onClick={() => deleteDoc(doc.id)}
                      disabled={loading}
                    >
                      Șterge
                    </button>
                  </article>
                ))
              )}
            </div>
          </section>
        </>
      )}
    </div>
  );
}

export default App;

# SemanticSearch Frontend

Un frontend simplu pentru proiectul `SemanticSearch`, construit cu React + Vite.

## Instalare

1. Deschide terminalul în `SemanticSearchFE`
2. Rulează `npm install`
3. Pornește aplicația cu `npm run dev`

Frontend-ul va porni implicit pe `http://localhost:3000`.

## Comportament așteptat backend

Frontend-ul încearcă să comunice cu backend-ul la `http://localhost:8080/api` folosind următoarele endpoint-uri:

- `GET /api/docs` — listează documentele existente
- `POST /api/search` — efectuează căutarea semantică
- `POST /api/docs/upload` — încarcă un document nou

Dacă backend-ul nu are exact aceste rute, va fi nevoie de ajustări în `src/App.jsx` sau în backend.

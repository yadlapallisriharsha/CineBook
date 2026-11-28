import { useCallback, useEffect, useState } from 'react';
import api, { errMsg } from '../api.js';

const empty = {
  title: '', description: '', posterUrl: '', durationMinutes: 120,
  director: '', castMembers: '', releaseYear: '', genreIds: [],
};

export default function AdminMovies() {
  const [movies, setMovies] = useState([]);
  const [genres, setGenres] = useState([]);
  const [form, setForm] = useState(empty);
  const [editId, setEditId] = useState(null);
  const [newGenre, setNewGenre] = useState('');
  const [error, setError] = useState('');

  // TMDB lookup
  const [query, setQuery] = useState('');
  const [results, setResults] = useState(null);
  const [searching, setSearching] = useState(false);
  const [lookupError, setLookupError] = useState('');

  const load = useCallback(() => {
    api.get('/movies').then((r) => setMovies(r.data)).catch((e) => setError(errMsg(e)));
    return api.get('/genres').then((r) => { setGenres(r.data); return r.data; });
  }, []);
  useEffect(() => { load(); }, [load]);

  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });
  const toggleGenre = (id) =>
    setForm({ ...form, genreIds: form.genreIds.includes(id) ? form.genreIds.filter((x) => x !== id) : [...form.genreIds, id] });

  // ---- search TMDB by title
  const search = async (e) => {
    e.preventDefault();
    if (!query.trim()) return;
    setSearching(true); setLookupError(''); setResults(null);
    try {
      const { data } = await api.get('/admin/tmdb/search', { params: { query: query.trim() } });
      setResults(data);
    } catch (err) { setLookupError(errMsg(err)); } finally { setSearching(false); }
  };

  // ---- pick one result -> fetch full details -> fill the form
  const useResult = async (item) => {
    setLookupError('');
    try {
      const { data: d } = await api.get(`/admin/tmdb/movies/${item.tmdbId}`);
      // map TMDB genre names to our genres, creating the ones we don't have yet
      let known = [...genres];
      const ids = [];
      for (const name of d.genres) {
        let g = known.find((x) => x.name.toLowerCase() === name.toLowerCase());
        if (!g) {
          try { g = (await api.post('/genres', { name })).data; known = [...known, g]; } catch { /* ignore */ }
        }
        if (g) ids.push(g.id);
      }
      setGenres(known);
      // keep editId: when you are editing an existing movie, "Use this movie" updates THAT movie
      // (showtimes and bookings are kept); when adding a new one, editId is null and a new movie is created.
      setForm({
        title: d.title, description: d.description || '', posterUrl: d.posterUrl || '',
        durationMinutes: d.durationMinutes, director: d.director || '', castMembers: d.castMembers || '',
        releaseYear: d.releaseYear || '', genreIds: ids,
      });
      setResults(null);
      window.scrollTo({ top: document.getElementById('movie-form')?.offsetTop - 80 || 0, behavior: 'smooth' });
    } catch (err) { setLookupError(errMsg(err)); }
  };

  const save = async (e) => {
    e.preventDefault(); setError('');
    const body = {
      ...form,
      durationMinutes: Number(form.durationMinutes),
      releaseYear: form.releaseYear ? Number(form.releaseYear) : null,
    };
    try {
      if (editId) await api.put(`/movies/${editId}`, body); else await api.post('/movies', body);
      setForm(empty); setEditId(null); load();
    } catch (err) { setError(errMsg(err)); }
  };

  const edit = (m) => {
    setEditId(m.id);
    setForm({
      title: m.title, description: m.description || '', posterUrl: m.posterUrl || '',
      durationMinutes: m.durationMinutes, director: m.director || '', castMembers: m.castMembers || '',
      releaseYear: m.releaseYear || '', genreIds: m.genres.map((g) => g.id),
    });
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const remove = async (m) => {
    if (!window.confirm(`Delete "${m.title}" and its showtimes?`)) return;
    try { await api.delete(`/movies/${m.id}`); load(); } catch (err) { setError(errMsg(err)); }
  };

  const addGenre = async () => {
    if (!newGenre.trim()) return;
    try { await api.post('/genres', { name: newGenre.trim() }); setNewGenre(''); load(); } catch (err) { setError(errMsg(err)); }
  };

  return (
    <>
      <div className="card">
        <h3>🔎 Find a movie online</h3>
        <p className="muted small">Type the movie name. Poster, description, duration, genres, director and cast are filled in automatically from TMDB. You can edit everything before saving.</p>
        <form className="row" onSubmit={search}>
          <input style={{ flex: 1, minWidth: 220 }} placeholder="e.g. Inception, RRR, Baahubali…" value={query} onChange={(e) => setQuery(e.target.value)} />
          <button className="btn" disabled={searching}>{searching ? 'Searching…' : 'Search'}</button>
        </form>
        {lookupError && <p className="error">{lookupError}</p>}
        {results && results.length === 0 && <p className="muted">No results. Try another spelling, or fill the form manually below.</p>}
        {results && results.length > 0 && (
          <div className="results">
            {results.map((r) => (
              <div className="result" key={r.tmdbId}>
                {r.posterUrl ? <img src={r.posterUrl} alt={r.title} /> : <div className="noposter">No poster</div>}
                <div>
                  <strong>{r.title}</strong> <span className="muted">{r.year || ''}</span>
                  <p className="muted small clamp">{r.overview}</p>
                  <button className="btn" type="button" onClick={() => useResult(r)}>Use this movie</button>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      <form id="movie-form" className="card form" onSubmit={save}>
        <h3>{editId ? 'Edit movie' : 'Add movie'}</h3>
        <div className="formgrid">
          {form.posterUrl && <img className="posterprev" src={form.posterUrl} alt="poster preview" />}
          <div className="form">
            <input placeholder="Title" value={form.title} onChange={set('title')} required />
            <textarea placeholder="Description" rows={3} value={form.description} onChange={set('description')} />
            <input placeholder="Poster image URL" value={form.posterUrl} onChange={set('posterUrl')} />
            <input placeholder="Director(s)" value={form.director} onChange={set('director')} />
            <input placeholder="Cast (comma separated)" value={form.castMembers} onChange={set('castMembers')} />
            <div className="row">
              <label>Duration (minutes) <input type="number" min={1} value={form.durationMinutes} onChange={set('durationMinutes')} required /></label>
              <label>Release year <input type="number" min={1888} max={2100} value={form.releaseYear} onChange={set('releaseYear')} /></label>
            </div>
          </div>
        </div>
        <div className="chips">
          {genres.map((g) => (
            <label key={g.id} className={form.genreIds.includes(g.id) ? 'on' : ''}>
              <input type="checkbox" checked={form.genreIds.includes(g.id)} onChange={() => toggleGenre(g.id)} /> {g.name}
            </label>
          ))}
        </div>
        <div className="row">
          <input placeholder="New genre…" value={newGenre} onChange={(e) => setNewGenre(e.target.value)} />
          <button type="button" className="btn ghost" onClick={addGenre}>Add genre</button>
        </div>
        {error && <p className="error">{error}</p>}
        <div className="row">
          <button className="btn">{editId ? 'Update' : 'Add movie'}</button>
          {(editId || form.title) && <button type="button" className="btn ghost" onClick={() => { setEditId(null); setForm(empty); }}>Clear</button>}
        </div>
      </form>

      <table className="table">
        <thead><tr><th>Title</th><th>Director</th><th>Genres</th><th>Duration</th><th /></tr></thead>
        <tbody>
          {movies.map((m) => (
            <tr key={m.id}>
              <td>{m.title}{m.releaseYear ? ` (${m.releaseYear})` : ''}</td>
              <td>{m.director || '—'}</td>
              <td>{m.genres.map((g) => g.name).join(', ')}</td>
              <td>{m.durationMinutes} min</td>
              <td className="right">
                <button className="btn ghost" onClick={() => edit(m)}>Edit</button>{' '}
                <button className="btn danger" onClick={() => remove(m)}>Delete</button>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </>
  );
}

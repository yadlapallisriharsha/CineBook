import { useCallback, useEffect, useState } from 'react';
import api, { errMsg, fmtDateTime, money } from '../api.js';
import HallBuilder from './HallBuilder.jsx';

export default function AdminShowtimes() {
  const [movies, setMovies] = useState([]);
  const [theaters, setTheaters] = useState([]);
  const [halls, setHalls] = useState([]);
  const [list, setList] = useState([]);
  const [form, setForm] = useState({ movieId: '', hallId: '', startTime: '', price: 250 });
  const [error, setError] = useState('');
  const [ok, setOk] = useState('');

  const load = useCallback(() => {
    api.get('/movies').then((r) => setMovies(r.data));
    api.get('/theaters').then((r) => setTheaters(r.data));
    api.get('/halls').then((r) => setHalls(r.data));
    api.get('/showtimes').then((r) => setList(r.data)).catch((e) => setError(errMsg(e)));
  }, []);
  useEffect(() => { load(); }, [load]);

  const add = async (e) => {
    e.preventDefault(); setError(''); setOk('');
    try {
      await api.post('/showtimes', { movieId: Number(form.movieId), hallId: Number(form.hallId),
        startTime: form.startTime, price: Number(form.price) });
      setOk('Showtime added'); load();
    } catch (err) { setError(errMsg(err)); }       // 409 = overlaps another show in that hall
  };

  const remove = async (s) => {
    if (!window.confirm('Delete this showtime?')) return;
    setError(''); setOk('');
    try { await api.delete(`/showtimes/${s.id}`); load(); } catch (err) { setError(errMsg(err)); }
  };

  const hallLabel = (h) => `${h.theaterName ? h.theaterName + ' · ' : ''}${h.name} (${h.capacity} seats)`;

  return (
    <>
      {error && <p className="error">{error}</p>}
      {ok && <p className="success">{ok}</p>}

      <form className="card form" onSubmit={add}>
        <h3>Schedule a showtime</h3>
        <select value={form.movieId} onChange={(e) => setForm({ ...form, movieId: e.target.value })} required>
          <option value="">Select movie</option>
          {movies.map((m) => <option key={m.id} value={m.id}>{m.title} ({m.durationMinutes} min)</option>)}
        </select>
        <select value={form.hallId} onChange={(e) => setForm({ ...form, hallId: e.target.value })} required>
          <option value="">Select theater · hall</option>
          {halls.map((h) => <option key={h.id} value={h.id}>{hallLabel(h)}</option>)}
        </select>
        <input type="datetime-local" value={form.startTime} onChange={(e) => setForm({ ...form, startTime: e.target.value })} required />
        <label>Price per seat (₹) <input type="number" min={0} value={form.price} onChange={(e) => setForm({ ...form, price: e.target.value })} required /></label>
        <p className="muted small">End time = start + movie duration + 15 min cleaning. Overlapping shows in the same hall are rejected.</p>
        <button className="btn">Add showtime</button>
      </form>

      <HallBuilder theaters={theaters} onCreated={load} onError={setError} onOk={setOk} />

      <table className="table">
        <thead><tr><th>Movie</th><th>Theater</th><th>Hall</th><th>Starts</th><th>Price</th><th /></tr></thead>
        <tbody>
          {list.map((s) => (
            <tr key={s.id}>
              <td>{s.movieTitle}</td><td>{s.theaterName ? `${s.theaterName}, ${s.city}` : '—'}</td>
              <td>{s.hallName}</td><td>{fmtDateTime(s.startTime)}</td><td>{money(s.price)}</td>
              <td className="right"><button className="btn danger" onClick={() => remove(s)}>Delete</button></td>
            </tr>
          ))}
        </tbody>
      </table>
    </>
  );
}

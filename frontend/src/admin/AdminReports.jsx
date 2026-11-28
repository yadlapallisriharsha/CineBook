import { useEffect, useState } from 'react';
import api, { errMsg, fmtDateTime, money } from '../api.js';

const iso = (d) => d.toISOString().slice(0, 10);

export default function AdminReports() {
  const today = new Date();
  const [from, setFrom] = useState(iso(new Date(today.getTime() - 30 * 864e5)));
  const [to, setTo] = useState(iso(new Date(today.getTime() + 30 * 864e5)));
  const [summary, setSummary] = useState(null);
  const [shows, setShows] = useState([]);
  const [movies, setMovies] = useState([]);
  const [error, setError] = useState('');

  useEffect(() => {
    setError('');
    const params = { from, to };
    Promise.all([
      api.get('/admin/reports/summary', { params }),
      api.get('/admin/reports/showtimes', { params }),
      api.get('/admin/reports/movies', { params }),
    ]).then(([s, sh, m]) => { setSummary(s.data); setShows(sh.data); setMovies(m.data); })
      .catch((e) => setError(errMsg(e)));
  }, [from, to]);

  return (
    <>
      <div className="filters">
        <label>From <input type="date" value={from} onChange={(e) => setFrom(e.target.value)} /></label>
        <label>To <input type="date" value={to} onChange={(e) => setTo(e.target.value)} /></label>
      </div>
      {error && <p className="error">{error}</p>}

      {summary && (
        <div className="stats">
          <div className="card stat"><small>Revenue</small><strong>{money(summary.revenue)}</strong></div>
          <div className="card stat"><small>Seats sold</small><strong>{summary.seatsSold} / {summary.totalCapacity}</strong></div>
          <div className="card stat"><small>Occupancy</small><strong>{summary.occupancyPercent}%</strong></div>
          <div className="card stat"><small>Bookings</small><strong>{summary.confirmedReservations}</strong><small>{summary.cancelledReservations} cancelled</small></div>
        </div>
      )}

      <h3>Per movie</h3>
      <table className="table">
        <thead><tr><th>Movie</th><th>Seats sold</th><th>Revenue</th></tr></thead>
        <tbody>{movies.map((m) => <tr key={m.movieId}><td>{m.title}</td><td>{m.seatsSold}</td><td>{money(m.revenue)}</td></tr>)}</tbody>
      </table>

      <h3>Per showtime</h3>
      <table className="table">
        <thead><tr><th>Movie</th><th>Hall</th><th>Starts</th><th>Sold / Capacity</th><th>Occupancy</th><th>Revenue</th></tr></thead>
        <tbody>
          {shows.map((s) => (
            <tr key={s.showtimeId}>
              <td>{s.movieTitle}</td><td>{s.hallName}</td><td>{fmtDateTime(s.startTime)}</td>
              <td>{s.seatsSold} / {s.capacity}</td>
              <td><div className="bar"><div style={{ width: `${s.occupancyPercent}%` }} /></div> {s.occupancyPercent}%</td>
              <td>{money(s.revenue)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </>
  );
}

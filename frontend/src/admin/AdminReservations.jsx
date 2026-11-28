import { useEffect, useState } from 'react';
import api, { errMsg, fmtDateTime, money } from '../api.js';

export default function AdminReservations() {
  const [page, setPage] = useState(0);
  const [data, setData] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    api.get('/admin/reservations', { params: { page, size: 15 } })
      .then((r) => setData(r.data)).catch((e) => setError(errMsg(e)));
  }, [page]);

  if (!data) return error ? <p className="error">{error}</p> : <p className="muted">Loading…</p>;

  return (
    <>
      <table className="table">
        <thead><tr><th>#</th><th>User</th><th>Movie</th><th>Show</th><th>Seats</th><th>Total</th><th>Status</th></tr></thead>
        <tbody>
          {data.items.map((r) => (
            <tr key={r.id}>
              <td>{r.id}</td><td>{r.userEmail}</td><td>{r.movieTitle}</td>
              <td>{r.hallName} · {fmtDateTime(r.startTime)}</td>
              <td>{r.seats.join(', ') || '—'}</td><td>{money(r.totalPrice)}</td>
              <td><span className={`badge ${r.status}`}>{r.status}</span></td>
            </tr>
          ))}
        </tbody>
      </table>
      <div className="row between">
        <span className="muted">{data.totalElements} reservations</span>
        <div className="row">
          <button className="btn ghost" disabled={page === 0} onClick={() => setPage(page - 1)}>Prev</button>
          <span className="muted">Page {data.page + 1} / {Math.max(data.totalPages, 1)}</span>
          <button className="btn ghost" disabled={page + 1 >= data.totalPages} onClick={() => setPage(page + 1)}>Next</button>
        </div>
      </div>
    </>
  );
}

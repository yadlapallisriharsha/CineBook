import { useCallback, useEffect, useState } from 'react';
import api, { errMsg, fmtDateTime, money } from '../api.js';
import PayBox from './PayBox.jsx';

export default function MyBookings() {
  const [items, setItems] = useState(null);
  const [error, setError] = useState('');

  const load = useCallback(() =>
    api.get('/reservations/me').then((r) => setItems(r.data)).catch((e) => setError(errMsg(e))), []);
  useEffect(() => { load(); }, [load]);

  const cancel = async (r) => {
    if (!window.confirm(`Cancel booking for ${r.movieTitle}?` + (r.status === 'CONFIRMED' ? ' Your payment will be refunded.' : ''))) return;
    try { await api.delete(`/reservations/${r.id}`); load(); } catch (e) { setError(errMsg(e)); }
  };

  if (!items) return error ? <p className="error">{error}</p> : <p className="muted">Loading…</p>;

  return (
    <>
      <h2>My bookings</h2>
      {error && <p className="error">{error}</p>}
      {items.length === 0 && <p className="muted">You have no bookings yet.</p>}
      {items.map((r) => (
        <div className="card booking" key={r.id}>
          <div className="row between">
            <div>
              <h3>{r.movieTitle}</h3>
              <p className="muted">{r.theaterName ? `${r.theaterName}${r.city ? ', ' + r.city : ''} · ` : ''}{r.hallName} · {fmtDateTime(r.startTime)}</p>
              <p>Seats: <strong>{r.seats.length ? r.seats.join(', ') : '—'}</strong> · {money(r.totalPrice)}</p>
            </div>
            <div className="right">
              <span className={`badge ${r.status}`}>{r.status}</span>
              {r.cancellable && <div><button className="btn ghost" onClick={() => cancel(r)}>Cancel</button></div>}
            </div>
          </div>
          {r.status === 'PENDING' && (
            <PayBox reservation={r} onPaid={load} onReleased={load} onExpired={load} />
          )}
        </div>
      ))}
    </>
  );
}

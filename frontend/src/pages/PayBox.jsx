import { useEffect, useState } from 'react';
import api, { errMsg, money } from '../api.js';

/** Payment panel for a PENDING reservation: countdown of the seat hold + pay / release buttons. */
export default function PayBox({ reservation, onPaid, onReleased, onExpired }) {
  const [method, setMethod] = useState('UPI');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [left, setLeft] = useState(() => Math.max(0, Math.floor((new Date(reservation.expiresAt) - Date.now()) / 1000)));

  useEffect(() => {
    const t = setInterval(() => {
      const s = Math.max(0, Math.floor((new Date(reservation.expiresAt) - Date.now()) / 1000));
      setLeft(s);
      if (s === 0) { clearInterval(t); onExpired?.(); }
    }, 1000);
    return () => clearInterval(t);
  }, [reservation.expiresAt]);

  const pay = async () => {
    setBusy(true); setError('');
    try {
      const { data } = await api.post(`/reservations/${reservation.id}/pay`, { method });
      onPaid?.(data);
    } catch (e) { setError(errMsg(e)); } finally { setBusy(false); }
  };

  const release = async () => {
    setBusy(true);
    try { await api.delete(`/reservations/${reservation.id}`); onReleased?.(); }
    catch (e) { setError(errMsg(e)); } finally { setBusy(false); }
  };

  const mm = String(Math.floor(left / 60)).padStart(2, '0');
  const ss = String(left % 60).padStart(2, '0');

  return (
    <div className="card paybox">
      <h3>Complete payment</h3>
      <p>Seats <strong>{reservation.seats.join(', ')}</strong> are held for you — <strong className={left < 60 ? 'error' : ''}>{mm}:{ss}</strong> left.</p>
      <p className="total">Amount: {money(reservation.totalPrice)}</p>
      <div className="methods">
        {['UPI', 'CARD', 'NETBANKING'].map((m) => (
          <label key={m} className={method === m ? 'on' : ''}>
            <input type="radio" name="method" checked={method === m} onChange={() => setMethod(m)} /> {m}
          </label>
        ))}
        <label className={method === 'FAIL' ? 'on' : ''} title="Demo only: simulates a declined payment">
          <input type="radio" name="method" checked={method === 'FAIL'} onChange={() => setMethod('FAIL')} /> Test: decline
        </label>
      </div>
      <p className="muted small">Demo mode: no real money is charged.</p>
      {error && <p className="error">{error}</p>}
      <div className="row">
        <button className="btn" disabled={busy || left === 0} onClick={pay}>Pay {money(reservation.totalPrice)}</button>
        <button className="btn ghost" disabled={busy} onClick={release}>Release seats</button>
      </div>
    </div>
  );
}

import { useCallback, useEffect, useMemo, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import api, { errMsg, fmtDateTime, money } from '../api.js';
import PayBox from './PayBox.jsx';

export default function SeatPage() {
  const { id } = useParams();
  const nav = useNavigate();
  const [data, setData] = useState(null);
  const [selected, setSelected] = useState([]);
  const [held, setHeld] = useState(null);   // PENDING reservation awaiting payment
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const load = useCallback(() =>
    api.get(`/showtimes/${id}/seats`).then((r) => setData(r.data)).catch((e) => setError(errMsg(e))), [id]);

  useEffect(() => { load(); }, [load]);

  // rows in order (A = closest to the screen); each row knows its category so we can draw section headers
  const { rows, tiers } = useMemo(() => {
    const m = new Map();
    const tierIndex = new Map();
    (data?.seats || []).forEach((s) => {
      if (!m.has(s.row)) m.set(s.row, []);
      m.get(s.row).push(s);
      if (!tierIndex.has(s.category)) tierIndex.set(s.category, { index: tierIndex.size, price: s.price });
    });
    return { rows: [...m.entries()], tiers: tierIndex };
  }, [data]);

  const bySeatId = useMemo(() => new Map((data?.seats || []).map((s) => [s.id, s])), [data]);

  const toggle = (s) => {
    if (!s.available || held) return;
    setSelected((cur) => cur.includes(s.id) ? cur.filter((x) => x !== s.id) : cur.length >= 10 ? cur : [...cur, s.id]);
  };

  const reserve = async () => {
    setBusy(true); setError('');
    try {
      const { data: r } = await api.post('/reservations', { showtimeId: Number(id), seatIds: selected });
      setHeld(r);
    } catch (e) {
      setError(errMsg(e));
      setSelected([]);
      load();                       // somebody else may have taken a seat: show the fresh map
    } finally { setBusy(false); }
  };

  if (!data) return error ? <p className="error">{error}</p> : <p className="muted">Loading…</p>;
  const st = data.showtime;
  const chosen = selected.map((i) => bySeatId.get(i)).filter(Boolean);
  const labels = chosen.map((s) => s.row + s.number);
  const total = chosen.reduce((sum, s) => sum + Number(s.price), 0);
  const showTierHeaders = tiers.size > 1;

  return (
    <>
      <h2>{st.movieTitle}</h2>
      <p className="muted">
        {st.theaterName ? `${st.theaterName}${st.city ? ', ' + st.city : ''} · ` : ''}
        {st.hallName} · {fmtDateTime(st.startTime)}
      </p>

      <div className="card">
        <div className="screen">SCREEN THIS WAY</div>
        <div className="seatmap">
          {rows.map(([row, seats], i) => {
            const cat = seats[0].category;
            const prevCat = i > 0 ? rows[i - 1][1][0].category : null;
            const t = tiers.get(cat);
            return (
              <div key={row}>
                {showTierHeaders && cat !== prevCat && (
                  <div className={`sectionbar t${t.index}`}>{cat.toUpperCase()} · {money(t.price)}</div>
                )}
                <div className="seatrow">
                  <span className="rowlabel">{row}</span>
                  {seats.map((s) => (
                    <button key={s.id} title={`${row}${s.number} · ${cat} · ${money(s.price)}`} onClick={() => toggle(s)}
                      className={`seat t${t.index} ${s.aisleAfter ? 'gap' : ''} ${!s.available ? 'taken' : selected.includes(s.id) ? 'sel' : ''}`}>
                      {s.number}
                    </button>
                  ))}
                  <span className="rowlabel">{row}</span>
                </div>
              </div>
            );
          })}
        </div>
        <div className="legend">
          {[...tiers.entries()].map(([name, t]) => (
            <span key={name}><i className={`seat t${t.index}`} /> {name} {money(t.price)}</span>
          ))}
          <span><i className="seat sel" /> Selected</span>
          <span><i className="seat taken" /> Booked</span>
        </div>
      </div>

      {error && <p className="error">{error}</p>}

      {held ? (
        <PayBox reservation={held}
          onPaid={() => nav('/bookings')}
          onReleased={() => { setHeld(null); setSelected([]); load(); }}
          onExpired={() => { setHeld(null); setSelected([]); setError('Your seat hold expired. Please select again.'); load(); }} />
      ) : (
        <div className="card row between">
          <div>
            <strong>{labels.length ? labels.join(', ') : 'No seats selected'}</strong>
            <div className="muted">Total: {money(total)}</div>
          </div>
          <button className="btn" disabled={!selected.length || busy} onClick={reserve}>
            {busy ? 'Holding…' : 'Continue to payment'}
          </button>
        </div>
      )}
    </>
  );
}

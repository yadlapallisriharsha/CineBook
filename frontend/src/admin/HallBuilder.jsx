import { useMemo, useState } from 'react';
import api, { errMsg } from '../api.js';

const PRESETS = {
  simple: [{ name: 'Standard', rows: 8, seatsPerRow: 10, priceMultiplier: 1, aisles: '5' }],
  cinema: [
    { name: 'Silver', rows: 3, seatsPerRow: 12, priceMultiplier: 1, aisles: '4,8' },
    { name: 'Gold', rows: 3, seatsPerRow: 12, priceMultiplier: 1.3, aisles: '4,8' },
    { name: 'Premium', rows: 2, seatsPerRow: 10, priceMultiplier: 1.8, aisles: '5' },
  ],
};

const parseAisles = (s) => String(s || '').split(',').map((x) => parseInt(x.trim(), 10)).filter((n) => n > 0);

/** Builds a hall: sections (front to back) with their own rows, seats, price multiplier and aisles, plus a live preview. */
export default function HallBuilder({ theaters, onCreated, onError, onOk }) {
  const [theaterId, setTheaterId] = useState('');
  const [name, setName] = useState('');
  const [sections, setSections] = useState(PRESETS.cinema.map((s) => ({ ...s })));
  const [busy, setBusy] = useState(false);

  const setSec = (i, k, v) => setSections(sections.map((s, j) => (j === i ? { ...s, [k]: v } : s)));
  const addSec = () => setSections([...sections, { name: 'New section', rows: 2, seatsPerRow: 10, priceMultiplier: 1, aisles: '' }]);
  const delSec = (i) => setSections(sections.filter((_, j) => j !== i));

  const totalRows = sections.reduce((n, s) => n + (Number(s.rows) || 0), 0);
  const totalSeats = sections.reduce((n, s) => n + (Number(s.rows) || 0) * (Number(s.seatsPerRow) || 0), 0);

  // preview rows: each is a list of seat cells with a gap marker
  const preview = useMemo(() => {
    const out = [];
    let r = 0;
    sections.forEach((s, si) => {
      const aisles = new Set(parseAisles(s.aisles));
      for (let i = 0; i < (Number(s.rows) || 0); i++) {
        const cells = [];
        for (let n = 1; n <= (Number(s.seatsPerRow) || 0); n++) cells.push({ n, gap: aisles.has(n) && n < Number(s.seatsPerRow) });
        out.push({ label: String.fromCharCode(65 + r++), tier: si, cells, first: i === 0, name: s.name, mult: s.priceMultiplier });
      }
    });
    return out;
  }, [sections]);

  const submit = async (e) => {
    e.preventDefault();
    onError(''); onOk('');
    if (totalRows > 26) { onError('A hall can have at most 26 rows in total.'); return; }
    setBusy(true);
    try {
      await api.post('/halls', {
        theaterId: Number(theaterId), name,
        sections: sections.map((s) => ({
          name: s.name, rows: Number(s.rows), seatsPerRow: Number(s.seatsPerRow),
          priceMultiplier: Number(s.priceMultiplier) || 1, aisles: parseAisles(s.aisles),
        })),
      });
      setName(''); onOk('Hall created'); onCreated();
    } catch (err) { onError(errMsg(err)); } finally { setBusy(false); }
  };

  return (
    <form className="card form" onSubmit={submit}>
      <h3>Add a hall (screen) to a theater</h3>
      {theaters.length === 0 && <p className="muted small">Add a theater first in the Theaters tab.</p>}
      <div className="row">
        <select value={theaterId} onChange={(e) => setTheaterId(e.target.value)} required>
          <option value="">Select theater</option>
          {theaters.map((t) => <option key={t.id} value={t.id}>{t.name} — {t.city}</option>)}
        </select>
        <input placeholder="Hall name (e.g. Screen 1)" value={name} onChange={(e) => setName(e.target.value)} required />
      </div>

      <div className="row">
        <span className="muted small">Layout:</span>
        <button type="button" className="btn ghost" onClick={() => setSections(PRESETS.cinema.map((s) => ({ ...s })))}>Silver / Gold / Premium</button>
        <button type="button" className="btn ghost" onClick={() => setSections(PRESETS.simple.map((s) => ({ ...s })))}>Simple grid</button>
      </div>

      <p className="muted small">Sections go <strong>front to back</strong> (first section is closest to the screen). Seat price = showtime price × multiplier.
        Aisles: seat numbers after which there is a walkway gap, e.g. <code>4,8</code>.</p>

      {sections.map((s, i) => (
        <div className={`secrow t${i}`} key={i}>
          <label>Section<input value={s.name} onChange={(e) => setSec(i, 'name', e.target.value)} required /></label>
          <label>Rows<input type="number" min={1} max={26} value={s.rows} onChange={(e) => setSec(i, 'rows', e.target.value)} /></label>
          <label>Seats/row<input type="number" min={1} max={40} value={s.seatsPerRow} onChange={(e) => setSec(i, 'seatsPerRow', e.target.value)} /></label>
          <label>Price ×<input type="number" min={0.5} max={10} step="0.05" value={s.priceMultiplier} onChange={(e) => setSec(i, 'priceMultiplier', e.target.value)} /></label>
          <label>Aisles after<input placeholder="4,8" value={s.aisles} onChange={(e) => setSec(i, 'aisles', e.target.value)} /></label>
          {sections.length > 1 && <button type="button" className="btn danger" onClick={() => delSec(i)}>✕</button>}
        </div>
      ))}
      <div className="row">
        <button type="button" className="btn ghost" onClick={addSec}>+ Add section</button>
        <span className="muted small">{totalRows} rows · {totalSeats} seats</span>
      </div>

      <div className="minimap">
        <div className="screen small">SCREEN</div>
        {preview.map((row) => (
          <div key={row.label}>
            {row.first && <div className={`minilabel t${row.tier}`}>{row.name} · ×{Number(row.mult) || 1}</div>}
            <div className="miniRow">
              <span className="rowlabel">{row.label}</span>
              {row.cells.map((c) => <i key={c.n} className={`mseat t${row.tier} ${c.gap ? 'gap' : ''}`} />)}
            </div>
          </div>
        ))}
      </div>

      <button className="btn" disabled={busy}>{busy ? 'Creating…' : 'Create hall'}</button>
    </form>
  );
}

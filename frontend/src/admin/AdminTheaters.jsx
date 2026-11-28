import { useCallback, useEffect, useState } from 'react';
import api, { errMsg } from '../api.js';

const empty = { name: '', city: '', address: '', latitude: '', longitude: '' };

export default function AdminTheaters() {
  const [list, setList] = useState([]);
  const [form, setForm] = useState(empty);
  const [editId, setEditId] = useState(null);
  const [error, setError] = useState('');
  const [ok, setOk] = useState('');

  const load = useCallback(() =>
    api.get('/theaters').then((r) => setList(r.data)).catch((e) => setError(errMsg(e))), []);
  useEffect(() => { load(); }, [load]);

  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  const save = async (e) => {
    e.preventDefault(); setError(''); setOk('');
    const body = {
      name: form.name, city: form.city, address: form.address,
      latitude: form.latitude === '' ? null : Number(form.latitude),
      longitude: form.longitude === '' ? null : Number(form.longitude),
    };
    try {
      if (editId) await api.put(`/theaters/${editId}`, body); else await api.post('/theaters', body);
      setOk(editId ? 'Theater updated' : 'Theater added');
      setForm(empty); setEditId(null); load();
    } catch (err) { setError(errMsg(err)); }
  };

  const edit = (t) => {
    setEditId(t.id);
    setForm({ name: t.name, city: t.city, address: t.address || '', latitude: t.latitude ?? '', longitude: t.longitude ?? '' });
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  return (
    <>
      <form className="card form" onSubmit={save}>
        <h3>{editId ? 'Edit theater' : 'Add theater'}</h3>
        <input placeholder="Theater name (e.g. CineBook Grand)" value={form.name} onChange={set('name')} required />
        <input placeholder="City (e.g. Hyderabad)" value={form.city} onChange={set('city')} required />
        <input placeholder="Address / area" value={form.address} onChange={set('address')} />
        <div className="row">
          <label>Latitude <input type="number" step="any" placeholder="17.4126" value={form.latitude} onChange={set('latitude')} /></label>
          <label>Longitude <input type="number" step="any" placeholder="78.4482" value={form.longitude} onChange={set('longitude')} /></label>
        </div>
        <p className="muted small">
          Coordinates are optional and power the "Near me" distance. In Google Maps, right-click the theater → the first line
          (e.g. 17.4126, 78.4482) is latitude, longitude; click it to copy.
        </p>
        {error && <p className="error">{error}</p>}
        {ok && <p className="success">{ok}</p>}
        <div className="row">
          <button className="btn">{editId ? 'Update' : 'Add theater'}</button>
          {editId && <button type="button" className="btn ghost" onClick={() => { setEditId(null); setForm(empty); }}>Cancel</button>}
        </div>
      </form>

      <table className="table">
        <thead><tr><th>Theater</th><th>City</th><th>Address</th><th>Coordinates</th><th /></tr></thead>
        <tbody>
          {list.map((t) => (
            <tr key={t.id}>
              <td>{t.name}</td><td>{t.city}</td><td>{t.address || '—'}</td>
              <td>{t.latitude != null ? `${t.latitude}, ${t.longitude}` : '—'}</td>
              <td className="right"><button className="btn ghost" onClick={() => edit(t)}>Edit</button></td>
            </tr>
          ))}
        </tbody>
      </table>
      <p className="muted small">Add halls (screens) to a theater in the Showtimes tab.</p>
    </>
  );
}

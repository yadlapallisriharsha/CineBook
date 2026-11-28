import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import api, { errMsg, fmtTime, money, todayStr } from '../api.js';

// distance between two lat/lng points in km (haversine)
const km = (a, b) => {
  const r = (x) => (x * Math.PI) / 180;
  const dLat = r(b.lat - a.lat), dLng = r(b.lng - a.lng);
  const h = Math.sin(dLat / 2) ** 2 + Math.cos(r(a.lat)) * Math.cos(r(b.lat)) * Math.sin(dLng / 2) ** 2;
  return 6371 * 2 * Math.atan2(Math.sqrt(h), Math.sqrt(1 - h));
};

const loadCity = () => { try { return localStorage.getItem('city') || ''; } catch { return ''; } };
const saveCity = (c) => { try { localStorage.setItem('city', c); } catch { /* ignore */ } };

export default function Movies() {
  const [date, setDate] = useState(todayStr());
  const [genreId, setGenreId] = useState('');
  const [q, setQ] = useState('');
  const [city, setCity] = useState(loadCity());
  const [theaterId, setTheaterId] = useState('');
  const [genres, setGenres] = useState([]);
  const [cities, setCities] = useState([]);
  const [theaters, setTheaters] = useState([]);
  const [pos, setPos] = useState(null);          // user's location {lat, lng}
  const [locMsg, setLocMsg] = useState('');
  const [movies, setMovies] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    api.get('/genres').then((r) => setGenres(r.data)).catch(() => {});
    api.get('/theaters/cities').then((r) => setCities(r.data)).catch(() => {});
    api.get('/theaters').then((r) => setTheaters(r.data)).catch(() => {});
  }, []);

  useEffect(() => {
    setLoading(true);
    setError('');
    const params = { date };
    if (genreId) params.genreId = genreId;
    if (q.trim()) params.q = q.trim();
    if (city) params.city = city;
    if (theaterId) params.theaterId = theaterId;
    api.get('/movies', { params })
      .then((r) => setMovies(r.data))
      .catch((e) => setError(errMsg(e)))
      .finally(() => setLoading(false));
  }, [date, genreId, q, city, theaterId]);

  const pickCity = (c) => { setCity(c); saveCity(c); setTheaterId(''); };
  const cityTheaters = useMemo(() => theaters.filter((t) => !city || t.city === city), [theaters, city]);

  // "Near me": ask the browser for the location, pick the closest theater's city
  const nearMe = () => {
    if (!navigator.geolocation) { setLocMsg('Your browser does not support location.'); return; }
    setLocMsg('Finding your location…');
    navigator.geolocation.getCurrentPosition(
      (p) => {
        const me = { lat: p.coords.latitude, lng: p.coords.longitude };
        setPos(me);
        const withCoords = theaters.filter((t) => t.latitude != null && t.longitude != null);
        if (!withCoords.length) { setLocMsg('No theater has map coordinates yet.'); return; }
        const nearest = withCoords
          .map((t) => ({ t, d: km(me, { lat: t.latitude, lng: t.longitude }) }))
          .sort((a, b) => a.d - b.d)[0];
        pickCity(nearest.t.city);
        setLocMsg(`Nearest: ${nearest.t.name}, ${nearest.t.city} (${nearest.d.toFixed(1)} km away)`);
      },
      () => setLocMsg('Location permission denied. Choose your city from the list instead.'),
      { enableHighAccuracy: false, timeout: 10000 }
    );
  };

  // group a movie's showtimes by theater, closest theater first when we know the user's location
  const grouped = (m) => {
    const map = new Map();
    m.showtimes.forEach((s) => {
      const key = s.theaterId ?? 0;
      if (!map.has(key)) {
        const dist = pos && s.latitude != null && s.longitude != null
          ? km(pos, { lat: s.latitude, lng: s.longitude }) : null;
        map.set(key, { name: s.theaterName || 'Theater', city: s.city, address: s.address, dist, slots: [] });
      }
      map.get(key).slots.push(s);
    });
    return [...map.values()].sort((a, b) =>
      a.dist != null && b.dist != null ? a.dist - b.dist : a.name.localeCompare(b.name));
  };

  return (
    <>
      <div className="filters">
        <label>City
          <select value={city} onChange={(e) => pickCity(e.target.value)}>
            <option value="">All cities</option>
            {cities.map((c) => <option key={c} value={c}>{c}</option>)}
          </select>
        </label>
        <label>Theater
          <select value={theaterId} onChange={(e) => setTheaterId(e.target.value)}>
            <option value="">All theaters</option>
            {cityTheaters.map((t) => <option key={t.id} value={t.id}>{t.name}</option>)}
          </select>
        </label>
        <button className="btn ghost" onClick={nearMe}>📍 Near me</button>
      </div>
      {locMsg && <p className="muted small">{locMsg}</p>}

      <div className="filters">
        <label>Date <input type="date" value={date} min={todayStr()} onChange={(e) => setDate(e.target.value)} /></label>
        <label>Genre
          <select value={genreId} onChange={(e) => setGenreId(e.target.value)}>
            <option value="">All</option>
            {genres.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}
          </select>
        </label>
        <input placeholder="🔍 Search title…" value={q} onChange={(e) => setQ(e.target.value)} />
      </div>

      {error && <p className="error">{error}</p>}
      {loading && <p className="muted">Loading…</p>}
      {!loading && !error && movies.length === 0 && <p className="muted">No movies showing for these filters.</p>}

      {movies.map((m) => (
        <article className="card movie" key={m.id}>
          <img src={m.posterUrl || 'https://placehold.co/300x450?text=No+Poster'} alt={m.title} />
          <div>
            <h3>{m.title}</h3>
            <p className="muted">
              {m.releaseYear ? `${m.releaseYear} · ` : ''}{m.genres.map((g) => g.name).join(' · ')} · {m.durationMinutes} min
            </p>
            <p>{m.description}</p>
            {m.director && <p className="small"><span className="muted">Director:</span> {m.director}</p>}
            {m.castMembers && <p className="small"><span className="muted">Cast:</span> {m.castMembers}</p>}

            {grouped(m).map((g) => (
              <div className="theatergroup" key={g.name + g.city}>
                <div className="theaterhead">
                  <strong>{g.name}</strong>
                  <span className="muted small"> {g.city}{g.address ? ` · ${g.address}` : ''}</span>
                  {g.dist != null && <span className="distance">{g.dist.toFixed(1)} km</span>}
                </div>
                <div className="slots">
                  {g.slots.map((s) => (
                    <Link key={s.id} to={`/showtimes/${s.id}`} className={`slot ${s.availableSeats === 0 ? 'full' : ''}`}>
                      <strong>{fmtTime(s.startTime)}</strong>
                      <small>{s.hallName} · {money(s.price)}</small>
                      <small>{s.availableSeats === 0 ? 'Sold out' : `${s.availableSeats} left`}</small>
                    </Link>
                  ))}
                </div>
              </div>
            ))}
          </div>
        </article>
      ))}
    </>
  );
}

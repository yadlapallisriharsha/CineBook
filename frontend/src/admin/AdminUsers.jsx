import { useCallback, useEffect, useState } from 'react';
import api, { errMsg } from '../api.js';

export default function AdminUsers() {
  const [users, setUsers] = useState([]);
  const [error, setError] = useState('');

  const load = useCallback(() =>
    api.get('/admin/users').then((r) => setUsers(r.data)).catch((e) => setError(errMsg(e))), []);
  useEffect(() => { load(); }, [load]);

  const promote = async (u) => {
    if (!window.confirm(`Make ${u.email} an admin?`)) return;
    try { await api.patch(`/admin/users/${u.id}/promote`); load(); } catch (e) { setError(errMsg(e)); }
  };

  return (
    <>
      {error && <p className="error">{error}</p>}
      <table className="table">
        <thead><tr><th>Name</th><th>Email</th><th>Role</th><th /></tr></thead>
        <tbody>
          {users.map((u) => (
            <tr key={u.id}>
              <td>{u.name}</td><td>{u.email}</td><td><span className={`badge ${u.role}`}>{u.role}</span></td>
              <td className="right">{u.role !== 'ADMIN' && <button className="btn ghost" onClick={() => promote(u)}>Promote to admin</button>}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </>
  );
}

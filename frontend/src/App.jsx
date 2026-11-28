import { Link, NavLink, Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { useAuth } from './auth.jsx';
import Movies from './pages/Movies.jsx';
import SeatPage from './pages/SeatPage.jsx';
import MyBookings from './pages/MyBookings.jsx';
import Login from './pages/Login.jsx';
import Admin from './admin/Admin.jsx';

function RequireAuth({ children, admin }) {
  const { user, isAdmin } = useAuth();
  const loc = useLocation();
  if (!user) return <Navigate to="/login" state={{ from: loc.pathname }} replace />;
  if (admin && !isAdmin) return <Navigate to="/" replace />;
  return children;
}

export default function App() {
  const { user, isAdmin, logout } = useAuth();
  return (
    <>
      <header className="nav">
        <Link to="/" className="brand">🎬 Cine<span>Book</span></Link>
        <nav>
          <NavLink to="/" end>Movies</NavLink>
          {user && <NavLink to="/bookings">My Bookings</NavLink>}
          {isAdmin && <NavLink to="/admin">Admin</NavLink>}
        </nav>
        <div className="nav-right">
          {user ? (
            <>
              <span className="muted">{user.name}{isAdmin && ' (admin)'}</span>
              <button className="btn ghost" onClick={logout}>Logout</button>
            </>
          ) : (
            <Link className="btn" to="/login">Login</Link>
          )}
        </div>
      </header>
      <main className="container">
        <Routes>
          <Route path="/" element={<Movies />} />
          <Route path="/login" element={<Login />} />
          <Route path="/showtimes/:id" element={<RequireAuth><SeatPage /></RequireAuth>} />
          <Route path="/bookings" element={<RequireAuth><MyBookings /></RequireAuth>} />
          <Route path="/admin/*" element={<RequireAuth admin><Admin /></RequireAuth>} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </main>
    </>
  );
}

import { NavLink, Navigate, Route, Routes } from 'react-router-dom';
import AdminMovies from './AdminMovies.jsx';
import AdminShowtimes from './AdminShowtimes.jsx';
import AdminTheaters from './AdminTheaters.jsx';
import AdminReservations from './AdminReservations.jsx';
import AdminReports from './AdminReports.jsx';
import AdminUsers from './AdminUsers.jsx';

export default function Admin() {
  return (
    <>
      <h2>Admin</h2>
      <div className="tabs">
        <NavLink to="movies">Movies</NavLink>
        <NavLink to="theaters">Theaters</NavLink>
        <NavLink to="showtimes">Showtimes</NavLink>
        <NavLink to="reservations">Reservations</NavLink>
        <NavLink to="reports">Reports</NavLink>
        <NavLink to="users">Users</NavLink>
      </div>
      <Routes>
        <Route index element={<Navigate to="reports" replace />} />
        <Route path="movies" element={<AdminMovies />} />
        <Route path="theaters" element={<AdminTheaters />} />
        <Route path="showtimes" element={<AdminShowtimes />} />
        <Route path="reservations" element={<AdminReservations />} />
        <Route path="reports" element={<AdminReports />} />
        <Route path="users" element={<AdminUsers />} />
      </Routes>
    </>
  );
}

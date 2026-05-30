import { Link, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext.jsx';

export default function Layout() {
  const { user, isAuthenticated, isAdmin, logout } = useAuth();
  const navigate = useNavigate();

  return (
    <div style={{ minHeight: '100vh', display: 'flex', flexDirection: 'column' }}>
      <header style={{
        background: 'var(--bg-elev)',
        borderBottom: '1px solid var(--border)',
        padding: '14px 24px',
      }}>
        <div style={{
          maxWidth: 1200, margin: '0 auto',
          display: 'flex', alignItems: 'center', gap: 24,
        }}>
          <Link to="/" style={{
            color: 'var(--text)', fontWeight: 700,
            fontSize: 18, letterSpacing: '-0.01em',
          }}>
            <span style={{ color: 'var(--primary)' }}>●</span> SeatHold
          </Link>
          <nav style={{ display: 'flex', gap: 16 }}>
            <Link to="/events" style={navLink}>Events</Link>
            {isAuthenticated && <Link to="/bookings" style={navLink}>My Bookings</Link>}
            {isAdmin && <Link to="/admin/events" style={navLink}>Admin</Link>}
          </nav>
          <div style={{ marginLeft: 'auto', display: 'flex', alignItems: 'center', gap: 12 }}>
            {isAuthenticated ? (
              <>
                <span className="muted" style={{ fontSize: 14 }}>
                  Hi, <strong style={{ color: 'var(--text)' }}>{user.username}</strong>
                </span>
                <button
                  className="secondary"
                  onClick={() => { logout(); navigate('/login'); }}
                >Logout</button>
              </>
            ) : (
              <>
                <Link to="/login"><button className="secondary">Login</button></Link>
                <Link to="/register"><button>Sign up</button></Link>
              </>
            )}
          </div>
        </div>
      </header>
      <main style={{ flex: 1 }}>
        <Outlet />
      </main>
      <footer style={{
        padding: '16px 24px', textAlign: 'center',
        color: 'var(--text-dim)', fontSize: 13,
        borderTop: '1px solid var(--border)',
      }}>
        SeatHold demo · built with Spring Boot, React, MySQL · concurrency-first design
      </footer>
    </div>
  );
}

const navLink = {
  color: 'var(--text-dim)',
  fontSize: 14,
  fontWeight: 500,
};

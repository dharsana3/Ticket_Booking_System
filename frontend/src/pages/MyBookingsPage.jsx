import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { bookingsApi } from '../api/endpoints.js';
import { useToast } from '../context/ToastContext.jsx';
import { extractErrorMessage } from '../api/client.js';

const STATUS_BADGE = {
  CONFIRMED: 'success',
  PENDING: 'warning',
  CANCELLED: 'danger',
  EXPIRED: 'muted',
  REFUNDED: 'info',
};

export default function MyBookingsPage() {
  const [bookings, setBookings] = useState([]);
  const [loading, setLoading] = useState(true);
  const toast = useToast();

  useEffect(() => {
    bookingsApi.myBookings({ size: 50 })
      .then((r) => setBookings(r.data.content))
      .catch((err) => toast.error(extractErrorMessage(err)))
      .finally(() => setLoading(false));
  }, [toast]);

  if (loading) return <div className="container"><p className="muted">Loading…</p></div>;

  return (
    <div className="container">
      <h1>My bookings</h1>
      <p className="muted">All bookings on your account.</p>

      {bookings.length === 0 && (
        <div className="card center">
          <p className="muted">You have no bookings yet.</p>
          <Link to="/events"><button style={{ marginTop: 12 }}>Browse events</button></Link>
        </div>
      )}

      <div className="col" style={{ marginTop: 16 }}>
        {bookings.map((b) => (
          <div key={b.id} className="card">
            <div className="spread">
              <div>
                <div style={{ fontWeight: 600 }}>{b.eventTitle}</div>
                <div className="muted" style={{ fontSize: 13, marginTop: 2 }}>
                  Ref: <code>{b.bookingReference}</code>
                </div>
                <div className="muted" style={{ fontSize: 13 }}>
                  Booked: {new Date(b.createdAt).toLocaleString()}
                </div>
              </div>
              <div style={{ textAlign: 'right' }}>
                <span className={`badge ${STATUS_BADGE[b.status] || 'muted'}`}>{b.status}</span>
                <div style={{ marginTop: 6, fontWeight: 700 }}>
                  ${Number(b.totalAmount).toFixed(2)}
                </div>
                <div className="muted" style={{ fontSize: 12 }}>
                  {b.seatCount} seat{b.seatCount > 1 ? 's' : ''}: {b.seats.map((s) => s.label).join(', ')}
                </div>
              </div>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}

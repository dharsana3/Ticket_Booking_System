import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { bookingsApi } from '../api/endpoints.js';
import { useToast } from '../context/ToastContext.jsx';
import { extractErrorMessage } from '../api/client.js';

export default function BookingConfirmedPage() {
  const { reference } = useParams();
  const [booking, setBooking] = useState(null);
  const [loading, setLoading] = useState(true);
  const toast = useToast();

  useEffect(() => {
    bookingsApi.get(reference)
      .then((r) => setBooking(r.data))
      .catch((err) => toast.error(extractErrorMessage(err)))
      .finally(() => setLoading(false));
  }, [reference, toast]);

  if (loading) return <div className="container"><p className="muted">Loading…</p></div>;
  if (!booking) return <div className="container"><p className="muted">Booking not found.</p></div>;

  const start = new Date(booking.eventStartTime);

  return (
    <div className="container" style={{ maxWidth: 540, marginTop: 32 }}>
      <div className="card center">
        <div style={{
          width: 56, height: 56, borderRadius: '50%', background: 'rgba(16,185,129,0.15)',
          color: 'var(--success)', display: 'inline-flex', alignItems: 'center',
          justifyContent: 'center', fontSize: 28, margin: '0 auto 12px',
        }}>✓</div>
        <h1>Booking confirmed</h1>
        <p className="muted">Reference</p>
        <div style={{
          fontSize: 18, fontWeight: 700, fontFamily: 'monospace',
          letterSpacing: '0.05em', margin: '4px 0 16px',
        }}>{booking.bookingReference}</div>

        <div style={{ textAlign: 'left', marginTop: 16 }}>
          <div className="spread"><span className="muted">Event</span><strong>{booking.eventTitle}</strong></div>
          <div className="spread"><span className="muted">Starts</span><strong>{start.toLocaleString()}</strong></div>
          <div className="spread"><span className="muted">Seats</span>
            <strong>{booking.seats.map((s) => s.label).join(', ')}</strong>
          </div>
          <div className="spread"><span className="muted">Total paid</span>
            <strong>${Number(booking.totalAmount).toFixed(2)}</strong>
          </div>
          <div className="spread"><span className="muted">Status</span>
            <span className="badge success">{booking.status}</span>
          </div>
        </div>

        <div className="row center" style={{ marginTop: 20 }}>
          <Link to="/bookings"><button className="secondary">My bookings</button></Link>
          <Link to="/events"><button>Browse more events</button></Link>
        </div>
      </div>
    </div>
  );
}

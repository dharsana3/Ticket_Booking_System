import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { eventsApi } from '../api/endpoints.js';
import { useToast } from '../context/ToastContext.jsx';
import { extractErrorMessage } from '../api/client.js';
import { useAuth } from '../context/AuthContext.jsx';

export default function EventDetailPage() {
  const { id } = useParams();
  const [event, setEvent] = useState(null);
  const [loading, setLoading] = useState(true);
  const toast = useToast();
  const { isAuthenticated } = useAuth();

  useEffect(() => {
    setLoading(true);
    eventsApi.get(id)
      .then((r) => setEvent(r.data))
      .catch((err) => toast.error(extractErrorMessage(err)))
      .finally(() => setLoading(false));
  }, [id, toast]);

  if (loading) return <div className="container"><p className="muted">Loading…</p></div>;
  if (!event) return <div className="container"><p className="muted">Event not found.</p></div>;

  const start = new Date(event.startTime);
  const end = event.endTime ? new Date(event.endTime) : null;
  const soldOut = event.availableSeats === 0;

  return (
    <div className="container">
      <div className="card">
        <div className="spread" style={{ marginBottom: 12 }}>
          <span className="badge info">{event.category}</span>
          <span className={`badge ${soldOut ? 'danger' : 'success'}`}>
            {soldOut ? 'Sold out' : `${event.availableSeats}/${event.totalSeats} seats available`}
          </span>
        </div>
        <h1>{event.title}</h1>
        {event.description && <p className="muted" style={{ marginTop: 8 }}>{event.description}</p>}

        <div style={{ marginTop: 16, display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
          <Stat label="Venue" value={event.venue || '—'} />
          <Stat label="Status" value={event.status} />
          <Stat label="Starts" value={start.toLocaleString()} />
          <Stat label="Ends" value={end ? end.toLocaleString() : '—'} />
        </div>

        <div style={{ marginTop: 24 }}>
          {isAuthenticated ? (
            <Link to={`/book/${event.id}`}>
              <button disabled={soldOut}>
                {soldOut ? 'Sold out' : 'Pick seats'}
              </button>
            </Link>
          ) : (
            <Link to="/login">
              <button>Sign in to book</button>
            </Link>
          )}
        </div>
      </div>
    </div>
  );
}

function Stat({ label, value }) {
  return (
    <div>
      <div className="muted" style={{ fontSize: 11, textTransform: 'uppercase', letterSpacing: '0.05em' }}>{label}</div>
      <div style={{ fontSize: 15, marginTop: 2 }}>{value}</div>
    </div>
  );
}

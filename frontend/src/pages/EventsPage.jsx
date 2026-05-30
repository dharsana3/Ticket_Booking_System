import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { eventsApi } from '../api/endpoints.js';
import { useToast } from '../context/ToastContext.jsx';
import { extractErrorMessage } from '../api/client.js';

const CATEGORIES = ['', 'MOVIE', 'CONCERT', 'SPORTS', 'THEATRE', 'TRAIN', 'FLIGHT', 'OTHER'];

export default function EventsPage() {
  const [events, setEvents] = useState([]);
  const [loading, setLoading] = useState(true);
  const [category, setCategory] = useState('');
  const toast = useToast();

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    eventsApi.list({ category: category || undefined, status: 'ON_SALE', size: 24 })
      .then((r) => { if (!cancelled) setEvents(r.data.content); })
      .catch((err) => toast.error(extractErrorMessage(err)))
      .finally(() => { if (!cancelled) setLoading(false); });
    return () => { cancelled = true; };
  }, [category, toast]);

  return (
    <div className="container">
      <div className="spread" style={{ marginBottom: 16 }}>
        <div>
          <h1>Browse events</h1>
          <p className="muted">Find a movie, concert, or live show and pick your seats.</p>
        </div>
        <div>
          <select value={category} onChange={(e) => setCategory(e.target.value)}
                  style={{ width: 200 }}>
            {CATEGORIES.map((c) => (
              <option key={c} value={c}>{c || 'All categories'}</option>
            ))}
          </select>
        </div>
      </div>

      {loading && <p className="muted">Loading events…</p>}
      {!loading && events.length === 0 && (
        <div className="card center">
          <p className="muted">No events found.</p>
        </div>
      )}

      <div style={{
        display: 'grid',
        gridTemplateColumns: 'repeat(auto-fill, minmax(280px, 1fr))',
        gap: 16,
      }}>
        {events.map((e) => <EventCard key={e.id} event={e} />)}
      </div>
    </div>
  );
}

function EventCard({ event }) {
  const start = new Date(event.startTime);
  const isSoldOut = event.availableSeats === 0;
  return (
    <Link to={`/events/${event.id}`} style={{ color: 'inherit' }}>
      <div className="card" style={{
        padding: 16, display: 'flex', flexDirection: 'column', gap: 8,
        transition: 'transform 120ms ease, border-color 120ms ease',
        cursor: 'pointer', height: '100%',
      }} onMouseEnter={(e) => {
        e.currentTarget.style.borderColor = 'var(--primary)';
        e.currentTarget.style.transform = 'translateY(-2px)';
      }} onMouseLeave={(e) => {
        e.currentTarget.style.borderColor = 'var(--border)';
        e.currentTarget.style.transform = 'translateY(0)';
      }}>
        <div className="spread">
          <span className="badge info">{event.category}</span>
          <span className={`badge ${isSoldOut ? 'danger' : 'success'}`}>
            {isSoldOut ? 'Sold out' : `${event.availableSeats} seats`}
          </span>
        </div>
        <h3>{event.title}</h3>
        <div className="muted" style={{ fontSize: 13 }}>
          {event.venue && <div>📍 {event.venue}</div>}
          <div>🕒 {start.toLocaleString()}</div>
        </div>
      </div>
    </Link>
  );
}

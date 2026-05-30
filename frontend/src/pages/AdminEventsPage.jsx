import { useEffect, useState } from 'react';
import { adminApi, eventsApi } from '../api/endpoints.js';
import { useToast } from '../context/ToastContext.jsx';
import { extractErrorMessage } from '../api/client.js';

const EMPTY = {
  title: '', description: '', venue: '', posterUrl: '',
  category: 'MOVIE',
  startTime: '',
  endTime: '',
  seatingTiers: [
    { tier: 'VIP', rows: 'A,B', seatsPerRow: 10, price: 25.0 },
    { tier: 'STANDARD', rows: 'C,D,E', seatsPerRow: 12, price: 12.0 },
  ],
};

export default function AdminEventsPage() {
  const [events, setEvents] = useState([]);
  const [form, setForm] = useState(EMPTY);
  const [loading, setLoading] = useState(true);
  const toast = useToast();

  const refresh = () => {
    setLoading(true);
    eventsApi.list({ size: 50 })
      .then((r) => setEvents(r.data.content))
      .catch((err) => toast.error(extractErrorMessage(err)))
      .finally(() => setLoading(false));
  };

  useEffect(() => { refresh(); }, []); // eslint-disable-line react-hooks/exhaustive-deps

  const submit = async (e) => {
    e.preventDefault();
    try {
      const payload = {
        ...form,
        startTime: new Date(form.startTime).toISOString(),
        endTime: form.endTime ? new Date(form.endTime).toISOString() : null,
        seatingTiers: form.seatingTiers.map((t) => ({
          tier: t.tier,
          rows: t.rows.split(',').map((s) => s.trim()).filter(Boolean),
          seatsPerRow: Number(t.seatsPerRow),
          price: Number(t.price),
        })),
      };
      await adminApi.createEvent(payload);
      toast.success('Event created');
      setForm(EMPTY);
      refresh();
    } catch (err) {
      toast.error(extractErrorMessage(err));
    }
  };

  const cancel = async (id) => {
    if (!window.confirm('Cancel this event?')) return;
    try {
      await adminApi.cancelEvent(id);
      toast.success('Event cancelled');
      refresh();
    } catch (err) { toast.error(extractErrorMessage(err)); }
  };

  const remove = async (id) => {
    if (!window.confirm('Delete this event permanently?')) return;
    try {
      await adminApi.deleteEvent(id);
      toast.success('Event deleted');
      refresh();
    } catch (err) { toast.error(extractErrorMessage(err)); }
  };

  const updateTier = (idx, key, value) => {
    const tiers = [...form.seatingTiers];
    tiers[idx] = { ...tiers[idx], [key]: value };
    setForm({ ...form, seatingTiers: tiers });
  };
  const addTier = () => setForm({
    ...form,
    seatingTiers: [...form.seatingTiers, { tier: 'PREMIUM', rows: 'F', seatsPerRow: 8, price: 18 }],
  });
  const removeTier = (idx) => setForm({
    ...form,
    seatingTiers: form.seatingTiers.filter((_, i) => i !== idx),
  });

  return (
    <div className="container" style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 16 }}>
      <div className="card">
        <h2>Create event</h2>
        <form onSubmit={submit} className="col" style={{ marginTop: 12 }}>
          <input placeholder="Title" required value={form.title}
                 onChange={(e) => setForm({ ...form, title: e.target.value })} />
          <textarea placeholder="Description" rows={2} value={form.description}
                    onChange={(e) => setForm({ ...form, description: e.target.value })} />
          <input placeholder="Venue" value={form.venue}
                 onChange={(e) => setForm({ ...form, venue: e.target.value })} />
          <input placeholder="Poster URL (optional)" value={form.posterUrl}
                 onChange={(e) => setForm({ ...form, posterUrl: e.target.value })} />
          <select value={form.category} onChange={(e) => setForm({ ...form, category: e.target.value })}>
            {['MOVIE', 'CONCERT', 'SPORTS', 'THEATRE', 'TRAIN', 'FLIGHT', 'OTHER'].map((c) => (
              <option key={c} value={c}>{c}</option>
            ))}
          </select>
          <div className="row">
            <label style={{ flex: 1 }}>
              <span className="muted" style={{ fontSize: 12 }}>Start</span>
              <input type="datetime-local" required value={form.startTime}
                     onChange={(e) => setForm({ ...form, startTime: e.target.value })} />
            </label>
            <label style={{ flex: 1 }}>
              <span className="muted" style={{ fontSize: 12 }}>End</span>
              <input type="datetime-local" value={form.endTime}
                     onChange={(e) => setForm({ ...form, endTime: e.target.value })} />
            </label>
          </div>

          <div>
            <div className="spread">
              <strong>Seating tiers</strong>
              <button type="button" className="secondary" onClick={addTier}>+ Add tier</button>
            </div>
            <div className="col" style={{ marginTop: 8 }}>
              {form.seatingTiers.map((t, idx) => (
                <div key={idx} style={{
                  background: 'var(--bg-elev-2)', padding: 12, borderRadius: 6,
                  display: 'grid', gridTemplateColumns: '1fr 1fr 1fr 1fr auto', gap: 8,
                }}>
                  <select value={t.tier} onChange={(e) => updateTier(idx, 'tier', e.target.value)}>
                    {['STANDARD', 'PREMIUM', 'VIP', 'BALCONY', 'RECLINER'].map((x) => (
                      <option key={x} value={x}>{x}</option>
                    ))}
                  </select>
                  <input placeholder="Rows (A,B)" value={t.rows}
                         onChange={(e) => updateTier(idx, 'rows', e.target.value)} />
                  <input type="number" min={1} max={100} value={t.seatsPerRow}
                         onChange={(e) => updateTier(idx, 'seatsPerRow', e.target.value)} />
                  <input type="number" step="0.01" min={0} value={t.price}
                         onChange={(e) => updateTier(idx, 'price', e.target.value)} />
                  <button type="button" className="danger"
                          onClick={() => removeTier(idx)} disabled={form.seatingTiers.length === 1}>×</button>
                </div>
              ))}
            </div>
          </div>

          <button type="submit">Create event</button>
        </form>
      </div>

      <div className="card">
        <h2>Events</h2>
        {loading && <p className="muted">Loading…</p>}
        <div className="col" style={{ marginTop: 12 }}>
          {events.map((e) => (
            <div key={e.id} style={{
              padding: 12, borderRadius: 6, background: 'var(--bg-elev-2)',
              border: '1px solid var(--border)',
            }}>
              <div className="spread">
                <div>
                  <div style={{ fontWeight: 600 }}>{e.title}</div>
                  <div className="muted" style={{ fontSize: 12 }}>
                    {e.category} · {e.venue} · {new Date(e.startTime).toLocaleString()}
                  </div>
                  <div className="muted" style={{ fontSize: 12 }}>
                    {e.availableSeats}/{e.totalSeats} available · status: {e.status}
                  </div>
                </div>
                <div className="row">
                  <button className="secondary" onClick={() => cancel(e.id)}
                          disabled={e.status === 'CANCELLED'}>Cancel</button>
                  <button className="danger" onClick={() => remove(e.id)}>Delete</button>
                </div>
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}

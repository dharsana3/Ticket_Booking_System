import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { bookingsApi, eventsApi, seatsApi } from '../api/endpoints.js';
import { useToast } from '../context/ToastContext.jsx';
import { extractErrorMessage } from '../api/client.js';
import SeatMap from '../components/SeatMap.jsx';
import { useSeatStream } from '../hooks/useSeatStream.js';
import { useCountdown, formatMmSs } from '../hooks/useCountdown.js';

export default function BookingPage() {
  const { eventId } = useParams();
  const navigate = useNavigate();
  const toast = useToast();

  const [event, setEvent] = useState(null);
  const [seats, setSeats] = useState([]);
  const [selectedIds, setSelectedIds] = useState(new Set());
  const [loading, setLoading] = useState(true);
  const [holding, setHolding] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const [hold, setHold] = useState(null); // { holdToken, expiresAt, seats[], totalAmount }
  const [paymentMethod, setPaymentMethod] = useState('CARD');

  const heldByMeRef = useRef(new Set());

  // Initial load -----------------------------------------------------------
  const refreshSeatMap = useCallback(() => {
    return seatsApi.getSeatMap(eventId)
      .then((r) => setSeats(r.data.seats))
      .catch((err) => toast.error(extractErrorMessage(err)));
  }, [eventId, toast]);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    Promise.all([eventsApi.get(eventId), seatsApi.getSeatMap(eventId)])
      .then(([e, m]) => {
        if (cancelled) return;
        setEvent(e.data);
        setSeats(m.data.seats);
      })
      .catch((err) => toast.error(extractErrorMessage(err)))
      .finally(() => { if (!cancelled) setLoading(false); });
    return () => { cancelled = true; };
  }, [eventId, toast]);

  // Real-time updates ------------------------------------------------------
  useSeatStream(eventId, useCallback((payload) => {
    if (!payload?.seatIds?.length) return;
    const ids = new Set(payload.seatIds);
    setSeats((cur) => cur.map((s) =>
      ids.has(s.id) ? { ...s, status: payload.newStatus } : s
    ));
    // If a seat we had selected was taken by someone else, drop it from selection
    setSelectedIds((cur) => {
      if (payload.newStatus === 'HELD' && !heldByMeRef.current.has([...ids][0])) {
        const next = new Set(cur);
        let removed = false;
        for (const id of ids) {
          if (next.delete(id) && !heldByMeRef.current.has(id)) {
            removed = true;
          }
        }
        if (removed) {
          toast.warning('Some of your selected seats were just taken by another user.');
        }
        return next;
      }
      return cur;
    });
  }, [toast]));

  // Selection -------------------------------------------------------------
  const toggleSeat = useCallback((seat) => {
    if (hold) return;
    setSelectedIds((cur) => {
      const next = new Set(cur);
      if (next.has(seat.id)) next.delete(seat.id);
      else next.add(seat.id);
      return next;
    });
  }, [hold]);

  const subtotal = useMemo(() => {
    return seats
      .filter((s) => selectedIds.has(s.id))
      .reduce((acc, s) => acc + Number(s.price), 0);
  }, [seats, selectedIds]);

  // Place hold ------------------------------------------------------------
  const placeHold = async () => {
    if (selectedIds.size === 0) return;
    setHolding(true);
    try {
      const seatIds = Array.from(selectedIds);
      const { data } = await bookingsApi.hold({ eventId: Number(eventId), seatIds });
      heldByMeRef.current = new Set(seatIds);
      setHold(data);
      toast.success(`Seats held for ${data.secondsRemaining}s. Complete payment!`);
      await refreshSeatMap();
    } catch (err) {
      toast.error(extractErrorMessage(err));
      await refreshSeatMap();
    } finally {
      setHolding(false);
    }
  };

  // Release hold ----------------------------------------------------------
  const releaseHold = async (silent = false) => {
    if (!hold) return;
    try {
      await bookingsApi.releaseHold(hold.holdToken);
    } catch { /* ignore */ }
    heldByMeRef.current = new Set();
    setHold(null);
    setSelectedIds(new Set());
    refreshSeatMap();
    if (!silent) toast.info('Hold released.');
  };

  // Confirm ---------------------------------------------------------------
  const confirm = async () => {
    if (!hold) return;
    setConfirming(true);
    try {
      const { data } = await bookingsApi.confirm({
        holdToken: hold.holdToken,
        paymentMethod,
      });
      heldByMeRef.current = new Set();
      toast.success(`Booking confirmed: ${data.bookingReference}`);
      navigate(`/bookings/confirmed/${data.bookingReference}`);
    } catch (err) {
      toast.error(extractErrorMessage(err));
      await refreshSeatMap();
    } finally {
      setConfirming(false);
    }
  };

  // Countdown effect: auto-clear UI hold when expired ---------------------
  const remaining = useCountdown(hold?.expiresAt);
  useEffect(() => {
    if (hold && remaining === 0) {
      toast.warning('Your hold has expired.');
      heldByMeRef.current = new Set();
      setHold(null);
      setSelectedIds(new Set());
      refreshSeatMap();
    }
  }, [remaining, hold, refreshSeatMap, toast]);

  if (loading) return <div className="container"><p className="muted">Loading…</p></div>;
  if (!event) return <div className="container"><p className="muted">Event not found.</p></div>;

  return (
    <div className="container" style={{ display: 'grid', gridTemplateColumns: '1fr 320px', gap: 16 }}>
      <div className="card">
        <div className="spread" style={{ marginBottom: 4 }}>
          <h2 style={{ margin: 0 }}>{event.title}</h2>
          <span className="badge info">{event.category}</span>
        </div>
        <p className="muted" style={{ fontSize: 13 }}>
          {event.venue} · {new Date(event.startTime).toLocaleString()}
        </p>

        <div style={{ marginTop: 24, overflowX: 'auto' }}>
          <SeatMap
            seats={seats}
            selectedIds={selectedIds}
            onToggle={toggleSeat}
            highlightHeldByMe={heldByMeRef.current}
          />
        </div>
      </div>

      <div className="card" style={{ position: 'sticky', top: 16, alignSelf: 'flex-start' }}>
        <h3>Your selection</h3>
        {!hold && selectedIds.size === 0 && (
          <p className="muted" style={{ fontSize: 13 }}>
            Click on available seats to select them. You can hold up to 10 at once.
          </p>
        )}

        {!hold && selectedIds.size > 0 && (
          <>
            <div className="col" style={{ marginTop: 8 }}>
              {seats.filter((s) => selectedIds.has(s.id)).map((s) => (
                <div key={s.id} className="spread" style={{ fontSize: 14 }}>
                  <span>
                    <strong>{s.label}</strong>{' '}
                    <span className="badge muted">{s.tier}</span>
                  </span>
                  <span>${Number(s.price).toFixed(2)}</span>
                </div>
              ))}
            </div>
            <hr style={{ border: 0, borderTop: '1px solid var(--border)', margin: '12px 0' }} />
            <div className="spread" style={{ fontWeight: 600 }}>
              <span>Subtotal</span>
              <span>${subtotal.toFixed(2)}</span>
            </div>
            <button onClick={placeHold} disabled={holding} style={{ marginTop: 12, width: '100%' }}>
              {holding ? 'Holding seats…' : `Hold ${selectedIds.size} seat${selectedIds.size > 1 ? 's' : ''}`}
            </button>
          </>
        )}

        {hold && (
          <>
            <div style={{
              background: 'rgba(245, 158, 11, 0.1)',
              border: '1px solid rgba(245, 158, 11, 0.3)',
              padding: 12, borderRadius: 8, marginBottom: 12,
            }}>
              <div className="muted" style={{ fontSize: 11, textTransform: 'uppercase', letterSpacing: '0.05em' }}>
                Hold expires in
              </div>
              <div style={{
                fontSize: 32, fontWeight: 700, color: 'var(--warning)',
                fontVariantNumeric: 'tabular-nums', marginTop: 2,
              }}>
                {formatMmSs(remaining)}
              </div>
            </div>

            <div className="col">
              {hold.seats.map((s) => (
                <div key={s.id} className="spread" style={{ fontSize: 14 }}>
                  <span><strong>{s.label}</strong> <span className="badge muted">{s.tier}</span></span>
                  <span>${Number(s.price).toFixed(2)}</span>
                </div>
              ))}
            </div>
            <hr style={{ border: 0, borderTop: '1px solid var(--border)', margin: '12px 0' }} />
            <div className="spread" style={{ fontWeight: 600 }}>
              <span>Total</span>
              <span>${Number(hold.totalAmount).toFixed(2)}</span>
            </div>

            <label style={{ display: 'block', marginTop: 12 }}>
              <span className="muted" style={{ fontSize: 12 }}>Payment method</span>
              <select value={paymentMethod} onChange={(e) => setPaymentMethod(e.target.value)}>
                <option value="CARD">Credit/Debit card</option>
                <option value="UPI">UPI</option>
                <option value="WALLET">Wallet</option>
                <option value="NETBANKING">Net banking</option>
              </select>
            </label>

            <button onClick={confirm} disabled={confirming || remaining === 0}
                    style={{ marginTop: 12, width: '100%' }}>
              {confirming ? 'Processing…' : `Pay $${Number(hold.totalAmount).toFixed(2)}`}
            </button>
            <button onClick={() => releaseHold(false)} className="secondary"
                    style={{ marginTop: 8, width: '100%' }}>
              Cancel
            </button>
          </>
        )}
      </div>
    </div>
  );
}

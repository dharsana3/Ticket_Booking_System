import { useMemo } from 'react';

/**
 * Renders an interactive grid of seats. Each row is shown on its own line;
 * seats are colour-coded by status and clickable when AVAILABLE.
 *
 * Props:
 *   seats: [{ id, rowLabel, seatNumber, label, tier, price, status, version }]
 *   selectedIds: Set<number>
 *   onToggle(seat): called when a seat is clicked
 *   highlightHeldByMe: Set<number> — seats currently held by *this user*, drawn green
 */
export default function SeatMap({ seats, selectedIds, onToggle, highlightHeldByMe = new Set() }) {
  const rows = useMemo(() => {
    const grouped = new Map();
    for (const s of seats) {
      if (!grouped.has(s.rowLabel)) grouped.set(s.rowLabel, []);
      grouped.get(s.rowLabel).push(s);
    }
    for (const [, arr] of grouped) arr.sort((a, b) => a.seatNumber - b.seatNumber);
    return Array.from(grouped.entries()).sort(([a], [b]) => a.localeCompare(b));
  }, [seats]);

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
      <Screen />
      <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
        {rows.map(([rowLabel, rowSeats]) => (
          <div key={rowLabel} style={{
            display: 'flex', alignItems: 'center', gap: 6, justifyContent: 'center',
          }}>
            <div style={{ width: 24, color: 'var(--text-dim)', fontSize: 12, textAlign: 'right' }}>
              {rowLabel}
            </div>
            {rowSeats.map((seat) => (
              <Seat key={seat.id}
                    seat={seat}
                    isSelected={selectedIds.has(seat.id)}
                    isMine={highlightHeldByMe.has(seat.id)}
                    onToggle={onToggle} />
            ))}
            <div style={{ width: 24 }}></div>
          </div>
        ))}
      </div>
      <Legend />
    </div>
  );
}

function Seat({ seat, isSelected, isMine, onToggle }) {
  const status = seat.status;
  const clickable = status === 'AVAILABLE' || (isMine && status === 'HELD');

  let bg, border, color = 'var(--text)';
  if (isMine && status === 'HELD') {
    bg = 'var(--success)';
    border = '#0a8967';
    color = 'white';
  } else if (isSelected) {
    bg = 'var(--seat-selected)';
    border = '#4f46e5';
    color = 'white';
  } else if (status === 'AVAILABLE') {
    bg = seat.tier === 'VIP' ? 'rgba(236, 72, 153, 0.18)' : 'var(--seat-available)';
    border = seat.tier === 'VIP' ? 'rgba(236, 72, 153, 0.5)' : 'var(--seat-available-border)';
  } else if (status === 'HELD') {
    bg = 'rgba(245, 158, 11, 0.25)';
    border = 'rgba(245, 158, 11, 0.5)';
    color = 'var(--seat-held)';
  } else if (status === 'BOOKED') {
    bg = 'var(--seat-booked)';
    border = '#334155';
    color = '#94a3b8';
  }

  return (
    <button
      type="button"
      disabled={!clickable}
      onClick={() => onToggle?.(seat)}
      title={`${seat.label} · ${seat.tier} · $${seat.price} · ${status}`}
      style={{
        background: bg,
        border: `1px solid ${border}`,
        color,
        borderRadius: 6,
        padding: 0,
        width: 30,
        height: 30,
        fontSize: 10,
        fontWeight: 600,
        cursor: clickable ? 'pointer' : 'not-allowed',
        opacity: status === 'BOOKED' ? 0.6 : 1,
        transition: 'transform 100ms ease',
        transform: isSelected ? 'scale(1.07)' : 'scale(1)',
      }}>
      {seat.seatNumber}
    </button>
  );
}

function Screen() {
  return (
    <div style={{
      height: 8,
      background: 'linear-gradient(180deg, var(--primary), transparent)',
      borderRadius: 6,
      margin: '0 60px 18px',
      position: 'relative',
    }}>
      <div style={{
        position: 'absolute', top: 12, left: 0, right: 0,
        textAlign: 'center', fontSize: 11, color: 'var(--text-dim)',
        letterSpacing: '0.3em', textTransform: 'uppercase',
      }}>SCREEN / STAGE</div>
    </div>
  );
}

function Legend() {
  const items = [
    { label: 'Available', bg: 'var(--seat-available)', border: 'var(--seat-available-border)' },
    { label: 'VIP', bg: 'rgba(236, 72, 153, 0.18)', border: 'rgba(236, 72, 153, 0.5)' },
    { label: 'Selected', bg: 'var(--seat-selected)', border: '#4f46e5' },
    { label: 'Your hold', bg: 'var(--success)', border: '#0a8967' },
    { label: 'Held (others)', bg: 'rgba(245, 158, 11, 0.25)', border: 'rgba(245, 158, 11, 0.5)' },
    { label: 'Booked', bg: 'var(--seat-booked)', border: '#334155' },
  ];
  return (
    <div style={{ display: 'flex', gap: 16, justifyContent: 'center',
                  marginTop: 18, flexWrap: 'wrap', fontSize: 12 }}>
      {items.map((it) => (
        <div key={it.label} style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
          <span style={{
            display: 'inline-block', width: 14, height: 14, borderRadius: 4,
            background: it.bg, border: `1px solid ${it.border}`,
          }} />
          <span className="muted">{it.label}</span>
        </div>
      ))}
    </div>
  );
}

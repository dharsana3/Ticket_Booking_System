import { useEffect, useState } from 'react';

/**
 * Returns the number of whole seconds remaining until `until` (an ISO string
 * or Date). Re-renders every second. Returns 0 once elapsed.
 */
export function useCountdown(until) {
  const target = until ? new Date(until).getTime() : 0;
  const compute = () => Math.max(0, Math.floor((target - Date.now()) / 1000));
  const [seconds, setSeconds] = useState(compute);

  useEffect(() => {
    if (!target) return undefined;
    setSeconds(compute());
    const id = setInterval(() => setSeconds(compute()), 1000);
    return () => clearInterval(id);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [target]);

  return seconds;
}

export function formatMmSs(totalSeconds) {
  const m = Math.floor(totalSeconds / 60);
  const s = totalSeconds % 60;
  return `${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}`;
}

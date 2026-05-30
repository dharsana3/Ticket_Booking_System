import { useEffect, useRef } from 'react';
import { Client } from '@stomp/stompjs';
import SockJS from 'sockjs-client/dist/sockjs';

/**
 * Subscribe to the per-event seat-change topic via STOMP-over-SockJS.
 *
 * The backend publishes payloads of shape:
 *   { eventId, seatIds: [Long], newStatus: 'HELD'|'BOOKED'|'AVAILABLE', timestamp }
 *
 * The callback is invoked with each payload. Connection is automatically
 * re-established on disconnect.
 */
export function useSeatStream(eventId, onChange) {
  const callbackRef = useRef(onChange);
  callbackRef.current = onChange;

  useEffect(() => {
    if (!eventId) return undefined;

    const client = new Client({
      webSocketFactory: () => new SockJS('/api/ws'),
      reconnectDelay: 3000,
      heartbeatIncoming: 10_000,
      heartbeatOutgoing: 10_000,
      onConnect: () => {
        client.subscribe(`/topic/events/${eventId}/seats`, (msg) => {
          try {
            const body = JSON.parse(msg.body);
            callbackRef.current?.(body);
          } catch (e) {
            console.warn('Failed to parse seat update', e);
          }
        });
      },
      onStompError: (frame) => {
        console.warn('STOMP error', frame.headers['message']);
      },
    });

    client.activate();
    return () => { client.deactivate(); };
  }, [eventId]);
}

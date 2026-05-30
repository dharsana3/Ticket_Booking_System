package com.booking.service.notification;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Broadcasts seat / booking state changes to subscribed WebSocket clients.
 *
 * Per-event channel:   /topic/events/{eventId}/seats
 * Per-user channel:    /queue/notifications  (sent via /user/{username}/queue/notifications)
 *
 * Async on a separate thread pool so a slow consumer can never back-pressure
 * the booking transaction.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RealtimeNotifier {

    private final SimpMessagingTemplate messagingTemplate;

    @Async("taskExecutor")
    public void broadcastSeatChange(Long eventId, List<Long> seatIds, String newStatus) {
        try {
            SeatChangePayload payload = SeatChangePayload.builder()
                    .eventId(eventId)
                    .seatIds(seatIds)
                    .newStatus(newStatus)
                    .timestamp(Instant.now())
                    .build();
            messagingTemplate.convertAndSend("/topic/events/" + eventId + "/seats", payload);
        } catch (Exception e) {
            log.warn("Failed to broadcast seat change for event {}: {}", eventId, e.getMessage());
        }
    }

    @Async("taskExecutor")
    public void notifyUser(Long userId, String type, String payload) {
        try {
            UserNotification msg = UserNotification.builder()
                    .type(type)
                    .payload(payload)
                    .timestamp(Instant.now())
                    .build();
            messagingTemplate.convertAndSendToUser(String.valueOf(userId),
                    "/queue/notifications", msg);
        } catch (Exception e) {
            log.warn("Failed to notify user {}: {}", userId, e.getMessage());
        }
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class SeatChangePayload {
        private Long eventId;
        private List<Long> seatIds;
        private String newStatus;
        private Instant timestamp;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class UserNotification {
        private String type;
        private String payload;
        private Instant timestamp;
    }
}

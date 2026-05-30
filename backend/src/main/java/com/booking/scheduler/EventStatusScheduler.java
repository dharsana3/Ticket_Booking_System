package com.booking.scheduler;

import com.booking.model.entity.Event;
import com.booking.model.enums.EventStatus;
import com.booking.repository.EventRepository;
import com.booking.repository.SeatRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Periodically updates event statuses:
 *   - Events that have ended are marked COMPLETED.
 *   - On-sale events with 0 available seats are marked SOLD_OUT.
 *   - Sold-out events with newly available seats (e.g. after expirations)
 *     are reverted to ON_SALE.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class EventStatusScheduler {

    private final EventRepository eventRepository;
    private final SeatRepository seatRepository;

    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    @Transactional
    public void syncEventStatuses() {
        Instant now = Instant.now();
        List<Event> events = eventRepository.findAll();
        int changed = 0;
        for (Event event : events) {
            if (event.getStatus() == EventStatus.CANCELLED) continue;

            if (event.getEndTime() != null && now.isAfter(event.getEndTime())
                    && event.getStatus() != EventStatus.COMPLETED) {
                event.setStatus(EventStatus.COMPLETED);
                changed++;
                continue;
            }

            long available = seatRepository.countAvailableByEventId(event.getId());
            event.setAvailableSeats((int) available);

            if (event.getStatus() == EventStatus.ON_SALE && available == 0) {
                event.setStatus(EventStatus.SOLD_OUT);
                changed++;
            } else if (event.getStatus() == EventStatus.SOLD_OUT && available > 0) {
                event.setStatus(EventStatus.ON_SALE);
                changed++;
            }
        }
        if (changed > 0) {
            log.info("[scheduler] Updated status for {} events", changed);
        }
    }
}

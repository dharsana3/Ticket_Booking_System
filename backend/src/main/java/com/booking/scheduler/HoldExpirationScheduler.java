package com.booking.scheduler;

import com.booking.model.entity.SeatHold;
import com.booking.repository.SeatHoldRepository;
import com.booking.service.BookingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Scheduled cleanup of expired holds.
 *
 * Runs at a fixed delay (configured via app.booking.cleanup-interval-ms).
 * Each expired hold is processed in its own REQUIRES_NEW transaction so that
 * a single bad row never aborts the entire batch.
 *
 * The job is safe to run on every node in a multi-node deployment: each call
 * to releaseExpiredHold is idempotent (only operates on ACTIVE + isExpired).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class HoldExpirationScheduler {

    private final SeatHoldRepository seatHoldRepository;
    private final BookingService bookingService;

    @Scheduled(fixedDelayString = "${app.booking.cleanup-interval-ms:30000}",
               initialDelay = 10_000)
    @Transactional(readOnly = true)
    public void releaseExpiredHolds() {
        long startedAt = System.nanoTime();
        List<SeatHold> expired = seatHoldRepository.findExpiredActiveHolds(Instant.now());
        if (expired.isEmpty()) return;

        log.info("[scheduler] Found {} expired holds to release", expired.size());

        AtomicInteger releasedSeats = new AtomicInteger();
        int processed = 0;
        for (SeatHold hold : expired) {
            try {
                int n = bookingService.releaseExpiredHold(hold.getId());
                releasedSeats.addAndGet(n);
                processed++;
            } catch (Exception e) {
                log.error("[scheduler] Failed to release hold id={}: {}", hold.getId(), e.getMessage());
            }
        }
        long elapsedMs = (System.nanoTime() - startedAt) / 1_000_000;
        log.info("[scheduler] Released {} seats across {} holds in {}ms",
                releasedSeats.get(), processed, elapsedMs);
    }
}

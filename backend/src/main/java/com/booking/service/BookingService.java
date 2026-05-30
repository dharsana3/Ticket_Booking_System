package com.booking.service;

import com.booking.config.BookingProperties;
import com.booking.dto.booking.BookingResponse;
import com.booking.dto.booking.ConfirmBookingRequest;
import com.booking.dto.booking.HoldRequest;
import com.booking.dto.booking.HoldResponse;
import com.booking.exception.BusinessException;
import com.booking.exception.HoldExpiredException;
import com.booking.exception.ResourceNotFoundException;
import com.booking.exception.SeatUnavailableException;
import com.booking.model.entity.*;
import com.booking.model.enums.*;
import com.booking.repository.*;
import com.booking.service.mapper.DtoMapper;
import com.booking.service.notification.RealtimeNotifier;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

/**
 * Core booking service.
 *
 * Concurrency strategy:
 *   1. A per-event ReentrantLock provides a fast in-JVM "fence" so that booking
 *      attempts on the same event are serialized inside this node, dramatically
 *      reducing DB lock contention on hot events without hurting other events.
 *   2. The DB transaction acquires a PESSIMISTIC_WRITE lock on the requested
 *      seat rows in a deterministic order (sorted by seat id) — this prevents
 *      classic A→B/B→A deadlocks.
 *   3. We then verify the seats are still AVAILABLE under the lock. If not,
 *      we throw SeatUnavailableException and the transaction rolls back.
 *   4. As a belt-and-braces safety net, we additionally run a conditional
 *      `UPDATE ... WHERE status = AVAILABLE` and check the row count, so even
 *      if the lock contract were violated the inconsistency would be caught.
 *   5. Event entity uses @Version for optimistic locking on its
 *      `availableSeats` counter, so two confirmations updating the counter
 *      simultaneously will be detected by Hibernate.
 *
 * Isolation:
 *   READ_COMMITTED is sufficient because pessimistic row locks already
 *   serialize the critical section per seat. Going higher (REPEATABLE_READ
 *   / SERIALIZABLE) would only add overhead.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BookingService {

    private final EventRepository eventRepository;
    private final SeatRepository seatRepository;
    private final SeatHoldRepository seatHoldRepository;
    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final BookingProperties bookingProperties;
    private final DtoMapper mapper;
    private final RealtimeNotifier notifier;
    private final PlatformTransactionManager txManager;

    private TransactionTemplate holdTxTemplate;

    /**
     * Per-event lock map. We never remove entries from this map for the
     * lifetime of a JVM, because removal would race with concurrent locking.
     * Memory pressure is negligible for realistic event counts.
     */
    private final ConcurrentHashMap<Long, ReentrantLock> eventLocks = new ConcurrentHashMap<>();

    @PostConstruct
    void init() {
        holdTxTemplate = new TransactionTemplate(txManager);
        holdTxTemplate.setIsolationLevel(TransactionTemplate.ISOLATION_READ_COMMITTED);
        holdTxTemplate.setTimeout(10);
    }

    // -----------------------------------------------------------------------
    // HOLD
    // -----------------------------------------------------------------------

    /**
     * Place a temporary hold on the requested seats. A successful hold creates
     * a SeatHold row, flips seat status AVAILABLE → HELD, and returns a
     * hold-token the user must present at confirmation time.
     *
     * Note: this method is intentionally NOT @Transactional. It acquires an
     * in-JVM fair lock first (per event) to serialize parallel attempts on the
     * same event, then opens a tight transaction via TransactionTemplate.
     */
    public HoldResponse holdSeats(Long userId, HoldRequest req) {
        validateHoldRequest(req);

        ReentrantLock lock = eventLocks.computeIfAbsent(req.getEventId(), k -> new ReentrantLock(true));
        boolean acquired;
        try {
            acquired = lock.tryLock(2, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException("INTERRUPTED", "Booking attempt interrupted",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
        if (!acquired) {
            throw new BusinessException("EVENT_BUSY",
                    "This event is receiving heavy traffic. Please retry in a moment.",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
        try {
            return holdTxTemplate.execute(status -> holdSeatsInTx(userId, req));
        } finally {
            lock.unlock();
        }
    }

    private HoldResponse holdSeatsInTx(Long userId, HoldRequest req) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId));

        Event event = eventRepository.findById(req.getEventId())
                .orElseThrow(() -> new ResourceNotFoundException("Event", req.getEventId()));

        if (event.getStatus() != EventStatus.ON_SALE) {
            throw new BusinessException("EVENT_NOT_ON_SALE",
                    "Event is not currently on sale: " + event.getStatus(),
                    HttpStatus.CONFLICT);
        }
        if (Instant.now().isAfter(event.getStartTime())) {
            throw new BusinessException("EVENT_STARTED",
                    "Event has already started", HttpStatus.CONFLICT);
        }

        // Always sort to acquire row locks in a consistent global order
        List<Long> orderedIds = req.getSeatIds().stream()
                .distinct()
                .sorted()
                .collect(Collectors.toList());

        List<Seat> seats;
        try {
            seats = seatRepository.findSeatsForUpdate(orderedIds);
        } catch (PessimisticLockingFailureException e) {
            throw new BusinessException("LOCK_TIMEOUT",
                    "Some of the seats are being booked by other users right now. Please retry.",
                    HttpStatus.CONFLICT);
        }

        if (seats.size() != orderedIds.size()) {
            throw new ResourceNotFoundException("One or more requested seats do not exist");
        }

        for (Seat s : seats) {
            if (!s.getEvent().getId().equals(req.getEventId())) {
                throw new BusinessException("SEAT_EVENT_MISMATCH",
                        "Seat " + s.getId() + " does not belong to event " + req.getEventId(),
                        HttpStatus.BAD_REQUEST);
            }
            if (s.getStatus() != SeatStatus.AVAILABLE) {
                throw new SeatUnavailableException(
                        "Seat " + s.getSeatLabel() + " is currently " + s.getStatus());
            }
        }

        // Defensive conditional update — must affect exactly seats.size() rows.
        // Catches violations of the lock contract or stale entity state.
        int updated = seatRepository.conditionalStatusUpdate(
                orderedIds, SeatStatus.AVAILABLE, SeatStatus.HELD);
        if (updated != seats.size()) {
            throw new SeatUnavailableException(
                    "Race condition detected: only " + updated + "/" + seats.size() +
                    " seats could be held. Please try again.");
        }

        Instant expiresAt = Instant.now().plusSeconds(bookingProperties.getHoldDurationSeconds());
        BigDecimal total = seats.stream().map(Seat::getPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        SeatHold hold = SeatHold.builder()
                .holdToken(UUID.randomUUID().toString())
                .user(user)
                .event(event)
                .seats(new HashSet<>(seats))
                .status(HoldStatus.ACTIVE)
                .expiresAt(expiresAt)
                .build();
        hold = seatHoldRepository.save(hold);

        // Update aggregate counter (Event uses @Version → optimistic lock here)
        event.setAvailableSeats(Math.max(0, event.getAvailableSeats() - seats.size()));

        // Re-fetch so the returned DTO has the up-to-date HELD status
        List<Seat> refreshedSeats = seatRepository.findAllById(orderedIds);

        log.info("Hold created token={} userId={} eventId={} seats={}",
                hold.getHoldToken(), userId, event.getId(),
                refreshedSeats.stream().map(Seat::getSeatLabel).toList());

        Long eventId = event.getId();
        registerAfterCommit(() -> notifier.broadcastSeatChange(eventId, orderedIds, "HELD"));

        return HoldResponse.builder()
                .holdToken(hold.getHoldToken())
                .eventId(event.getId())
                .seats(mapper.toSeatResponses(refreshedSeats))
                .totalAmount(total)
                .expiresAt(expiresAt)
                .secondsRemaining(Duration.between(Instant.now(), expiresAt).getSeconds())
                .build();
    }

    private void validateHoldRequest(HoldRequest req) {
        if (req.getSeatIds() == null || req.getSeatIds().isEmpty()) {
            throw new BusinessException("INVALID_REQUEST", "No seats requested");
        }
        if (req.getSeatIds().size() > bookingProperties.getMaxSeatsPerBooking()) {
            throw new BusinessException("TOO_MANY_SEATS",
                    "You can book a maximum of " + bookingProperties.getMaxSeatsPerBooking() + " seats per request");
        }
    }

    // -----------------------------------------------------------------------
    // CONFIRM
    // -----------------------------------------------------------------------

    @Transactional(isolation = Isolation.READ_COMMITTED, timeout = 15)
    public BookingResponse confirmBooking(Long userId, ConfirmBookingRequest req) {
        SeatHold hold = seatHoldRepository.findByHoldToken(req.getHoldToken())
                .orElseThrow(() -> new ResourceNotFoundException("Hold token not found"));

        if (!hold.getUser().getId().equals(userId)) {
            throw new BusinessException("FORBIDDEN_HOLD",
                    "This hold does not belong to the current user", HttpStatus.FORBIDDEN);
        }
        if (hold.getStatus() != HoldStatus.ACTIVE) {
            throw new HoldExpiredException("Hold is no longer active (" + hold.getStatus() + ")");
        }
        if (hold.isExpired()) {
            throw new HoldExpiredException("Hold has expired. Please try again.");
        }

        List<Long> seatIds = hold.getSeats().stream().map(Seat::getId).sorted().toList();
        List<Seat> seats = seatRepository.findSeatsForUpdate(seatIds);

        for (Seat s : seats) {
            if (s.getStatus() != SeatStatus.HELD) {
                throw new SeatUnavailableException(
                        "Seat " + s.getSeatLabel() + " is in unexpected state " + s.getStatus());
            }
        }

        Event event = hold.getEvent();
        BigDecimal total = seats.stream().map(Seat::getPrice).reduce(BigDecimal.ZERO, BigDecimal::add);

        Booking booking = Booking.builder()
                .bookingReference(generateReference())
                .user(hold.getUser())
                .event(event)
                .seats(new HashSet<>(seats))
                .status(BookingStatus.PENDING)
                .totalAmount(total)
                .seatCount(seats.size())
                .build();
        booking = bookingRepository.save(booking);

        Payment payment = processPayment(booking, req.getPaymentMethod());

        if (payment.getStatus() == PaymentStatus.SUCCESS) {
            int updated = seatRepository.conditionalStatusUpdate(
                    seatIds, SeatStatus.HELD, SeatStatus.BOOKED);
            if (updated != seats.size()) {
                throw new SeatUnavailableException(
                        "Failed to finalize booking: some seats changed state concurrently.");
            }
            booking.setStatus(BookingStatus.CONFIRMED);
            booking.setConfirmedAt(Instant.now());
            hold.setStatus(HoldStatus.CONFIRMED);
        } else {
            booking.setStatus(BookingStatus.CANCELLED);
            booking.setCancelledAt(Instant.now());
            hold.setStatus(HoldStatus.RELEASED);
            hold.setReleasedAt(Instant.now());
            seatRepository.conditionalStatusUpdate(seatIds, SeatStatus.HELD, SeatStatus.AVAILABLE);
            event.setAvailableSeats(event.getAvailableSeats() + seats.size());
        }

        log.info("Booking ref={} status={} userId={} eventId={} seats={}",
                booking.getBookingReference(), booking.getStatus(), userId, event.getId(), seatIds);

        Long eventId = event.getId();
        BookingStatus finalStatus = booking.getStatus();
        String ref = booking.getBookingReference();
        registerAfterCommit(() -> {
            notifier.broadcastSeatChange(eventId, seatIds,
                    finalStatus == BookingStatus.CONFIRMED ? "BOOKED" : "AVAILABLE");
            notifier.notifyUser(userId, "BOOKING_" + finalStatus, ref);
        });

        List<Seat> refreshed = seatRepository.findAllById(seatIds);
        booking.setSeats(new HashSet<>(refreshed));
        return mapper.toBookingResponse(booking);
    }

    private Payment processPayment(Booking booking, String paymentMethod) {
        // Simulated gateway. In production this would call an external SDK and
        // only persist after the gateway confirms.
        Payment payment = Payment.builder()
                .booking(booking)
                .transactionId(UUID.randomUUID().toString())
                .amount(booking.getTotalAmount())
                .currency("USD")
                .paymentMethod(paymentMethod)
                .status(PaymentStatus.SUCCESS)
                .gatewayReference("SIM-" + System.currentTimeMillis())
                .completedAt(Instant.now())
                .build();
        return paymentRepository.save(payment);
    }

    private String generateReference() {
        return "BK-" + Long.toHexString(System.currentTimeMillis()).toUpperCase()
                + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    // -----------------------------------------------------------------------
    // RELEASE / CANCEL
    // -----------------------------------------------------------------------

    @Transactional
    public void releaseHold(Long userId, String holdToken) {
        SeatHold hold = seatHoldRepository.findByHoldToken(holdToken)
                .orElseThrow(() -> new ResourceNotFoundException("Hold token not found"));
        if (!hold.getUser().getId().equals(userId)) {
            throw new BusinessException("FORBIDDEN_HOLD",
                    "This hold does not belong to the current user", HttpStatus.FORBIDDEN);
        }
        if (hold.getStatus() != HoldStatus.ACTIVE) return;

        List<Long> seatIds = hold.getSeats().stream().map(Seat::getId).sorted().toList();
        int released = seatRepository.releaseHeldSeats(seatIds);

        hold.setStatus(HoldStatus.RELEASED);
        hold.setReleasedAt(Instant.now());

        Event event = hold.getEvent();
        event.setAvailableSeats(event.getAvailableSeats() + released);

        log.info("Hold released token={} userId={} released={}", holdToken, userId, released);
        Long eventId = event.getId();
        registerAfterCommit(() -> notifier.broadcastSeatChange(eventId, seatIds, "AVAILABLE"));
    }

    /**
     * Idempotent expiration of a single hold — called by the scheduler in its
     * own transaction so a single bad row never aborts the whole batch.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int releaseExpiredHold(Long holdId) {
        SeatHold hold = seatHoldRepository.findById(holdId).orElse(null);
        if (hold == null || hold.getStatus() != HoldStatus.ACTIVE) {
            return 0;
        }
        if (!hold.isExpired()) {
            return 0;
        }
        List<Long> seatIds = hold.getSeats().stream().map(Seat::getId).sorted().toList();
        int released = seatRepository.releaseHeldSeats(seatIds);

        hold.setStatus(HoldStatus.EXPIRED);
        hold.setReleasedAt(Instant.now());

        Event event = hold.getEvent();
        event.setAvailableSeats(event.getAvailableSeats() + released);

        Long eventId = event.getId();
        registerAfterCommit(() -> notifier.broadcastSeatChange(eventId, seatIds, "AVAILABLE"));
        return released;
    }

    // -----------------------------------------------------------------------
    // QUERY
    // -----------------------------------------------------------------------

    @Transactional(readOnly = true)
    public Page<BookingResponse> getUserBookings(Long userId, Pageable pageable) {
        return bookingRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable)
                .map(mapper::toBookingResponse);
    }

    @Transactional(readOnly = true)
    public BookingResponse getBookingByReference(Long userId, String reference) {
        Booking booking = bookingRepository.findByBookingReference(reference)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", reference));
        if (!booking.getUser().getId().equals(userId)) {
            throw new BusinessException("FORBIDDEN_BOOKING",
                    "You don't have access to this booking", HttpStatus.FORBIDDEN);
        }
        return mapper.toBookingResponse(booking);
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    /**
     * Run an action only AFTER the surrounding transaction commits successfully.
     * Critical for WebSocket notifications — we must not announce "seat held"
     * if the transaction ends up rolling back.
     */
    private void registerAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        action.run();
                    } catch (Exception e) {
                        log.warn("afterCommit action failed: {}", e.getMessage());
                    }
                }
            });
        } else {
            action.run();
        }
    }
}

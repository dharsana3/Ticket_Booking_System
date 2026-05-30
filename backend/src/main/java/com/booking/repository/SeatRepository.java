package com.booking.repository;

import com.booking.model.entity.Seat;
import com.booking.model.enums.SeatStatus;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

@Repository
public interface SeatRepository extends JpaRepository<Seat, Long> {

    List<Seat> findByEventIdOrderByRowLabelAscSeatNumberAsc(Long eventId);

    long countByEventIdAndStatus(Long eventId, SeatStatus status);

    /**
     * Pessimistic write lock on a SET of seats — the heart of safe concurrent booking.
     *
     * IMPORTANT: seat IDs MUST be ordered (e.g. sorted ascending) by callers before
     * invoking this method. Acquiring locks in a consistent global order across all
     * callers prevents classic A→B / B→A deadlocks when two transactions try to hold
     * the same pair of seats.
     *
     * Combined with `jakarta.persistence.lock.timeout`, MySQL/InnoDB will fail fast
     * rather than waiting the default 50s if seats are already locked by another tx.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints({
            @QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000")
    })
    @Query("SELECT s FROM Seat s WHERE s.id IN :seatIds ORDER BY s.id ASC")
    List<Seat> findSeatsForUpdate(@Param("seatIds") Collection<Long> seatIds);

    /**
     * Conditional, atomic status update used as a lock-free fast path:
     * "claim AVAILABLE seats only if still AVAILABLE". Returns row count;
     * if it doesn't equal the number of requested seats, the caller knows
     * at least one seat was taken concurrently and must roll back.
     *
     * This combines well with @Version (optimistic) when conflicts are rare,
     * and with PESSIMISTIC_WRITE when conflicts are frequent (hot events).
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Seat s " +
            "SET s.status = :targetStatus " +
            "WHERE s.id IN :seatIds " +
            "AND s.status = :expectedStatus")
    int conditionalStatusUpdate(@Param("seatIds") Collection<Long> seatIds,
                                @Param("expectedStatus") SeatStatus expectedStatus,
                                @Param("targetStatus") SeatStatus targetStatus);

    /**
     * Bulk-mark seats AVAILABLE again when their hold expires. Driven from the
     * scheduler. Skips rows already terminal (BOOKED) to be safe against races.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Seat s SET s.status = com.booking.model.enums.SeatStatus.AVAILABLE " +
            "WHERE s.id IN :seatIds AND s.status = com.booking.model.enums.SeatStatus.HELD")
    int releaseHeldSeats(@Param("seatIds") Collection<Long> seatIds);

    @Query("SELECT s FROM Seat s WHERE s.event.id = :eventId AND s.status = :status")
    List<Seat> findByEventIdAndStatus(@Param("eventId") Long eventId,
                                      @Param("status") SeatStatus status);

    @Query("SELECT COUNT(s) FROM Seat s WHERE s.event.id = :eventId AND s.status = com.booking.model.enums.SeatStatus.AVAILABLE")
    long countAvailableByEventId(@Param("eventId") Long eventId);

    @Query("SELECT s.id FROM Seat s " +
            "WHERE s.event.id = :eventId AND s.updatedAt > :since")
    List<Long> findRecentlyUpdatedSeatIds(@Param("eventId") Long eventId,
                                          @Param("since") Instant since);
}

package com.booking.repository;

import com.booking.model.entity.Booking;
import com.booking.model.enums.BookingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {

    Optional<Booking> findByBookingReference(String bookingReference);

    Page<Booking> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Page<Booking> findByEventIdOrderByCreatedAtDesc(Long eventId, Pageable pageable);

    @Query("SELECT b FROM Booking b WHERE b.user.id = :userId AND b.status = :status")
    List<Booking> findByUserIdAndStatus(@Param("userId") Long userId,
                                        @Param("status") BookingStatus status);

    long countByEventIdAndStatus(Long eventId, BookingStatus status);

    @Query("SELECT b.status, COUNT(b) FROM Booking b WHERE b.event.id = :eventId GROUP BY b.status")
    List<Object[]> aggregateStatusesByEvent(@Param("eventId") Long eventId);
}

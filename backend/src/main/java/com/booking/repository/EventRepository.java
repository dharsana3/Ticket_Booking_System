package com.booking.repository;

import com.booking.model.entity.Event;
import com.booking.model.enums.EventCategory;
import com.booking.model.enums.EventStatus;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface EventRepository extends JpaRepository<Event, Long> {

    Page<Event> findByStatus(EventStatus status, Pageable pageable);

    Page<Event> findByCategoryAndStatus(EventCategory category, EventStatus status, Pageable pageable);

    @Query("SELECT e FROM Event e WHERE e.startTime > :now AND e.status IN :statuses ORDER BY e.startTime ASC")
    Page<Event> findUpcomingEvents(@Param("now") Instant now,
                                   @Param("statuses") List<EventStatus> statuses,
                                   Pageable pageable);

    /**
     * Pessimistic write lock on an event for high-impact admin operations
     * (e.g. cancelling event, regenerating seat layout). Forces serialization.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000"))
    @Query("SELECT e FROM Event e WHERE e.id = :id")
    Optional<Event> findByIdForUpdate(@Param("id") Long id);
}

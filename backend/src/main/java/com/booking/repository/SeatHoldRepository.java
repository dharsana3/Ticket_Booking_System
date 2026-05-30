package com.booking.repository;

import com.booking.model.entity.SeatHold;
import com.booking.model.enums.HoldStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface SeatHoldRepository extends JpaRepository<SeatHold, Long> {

    Optional<SeatHold> findByHoldToken(String holdToken);

    @Query("SELECT h FROM SeatHold h WHERE h.user.id = :userId AND h.status = :status")
    List<SeatHold> findByUserIdAndStatus(@Param("userId") Long userId,
                                         @Param("status") HoldStatus status);

    /**
     * Used by the scheduled cleanup job. Limited at the SQL level via pageable
     * by callers to bound per-tick batch size.
     */
    @Query("SELECT h FROM SeatHold h WHERE h.status = com.booking.model.enums.HoldStatus.ACTIVE " +
            "AND h.expiresAt < :now")
    List<SeatHold> findExpiredActiveHolds(@Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE SeatHold h SET h.status = com.booking.model.enums.HoldStatus.EXPIRED, " +
            "h.releasedAt = :now " +
            "WHERE h.id IN :ids AND h.status = com.booking.model.enums.HoldStatus.ACTIVE")
    int markExpired(@Param("ids") List<Long> ids, @Param("now") Instant now);
}

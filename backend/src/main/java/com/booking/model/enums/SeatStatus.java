package com.booking.model.enums;

/**
 * Lifecycle of a seat in the booking system.
 *
 * AVAILABLE: free, can be held.
 * HELD: temporarily reserved by a user (via a SeatHold) but not yet paid.
 * BOOKED: confirmed booking, payment captured.
 * EXPIRED: terminal state for a hold that timed out (transient marker used in projections).
 */
public enum SeatStatus {
    AVAILABLE,
    HELD,
    BOOKED,
    EXPIRED
}

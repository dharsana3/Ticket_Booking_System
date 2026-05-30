package com.booking.exception;

import org.springframework.http.HttpStatus;

public class SeatUnavailableException extends BusinessException {
    public SeatUnavailableException(String message) {
        super("SEAT_UNAVAILABLE", message, HttpStatus.CONFLICT);
    }
}

package com.booking.exception;

import org.springframework.http.HttpStatus;

public class HoldExpiredException extends BusinessException {
    public HoldExpiredException(String message) {
        super("HOLD_EXPIRED", message, HttpStatus.GONE);
    }
}

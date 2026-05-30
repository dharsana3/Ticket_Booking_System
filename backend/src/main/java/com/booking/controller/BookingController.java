package com.booking.controller;

import com.booking.dto.booking.BookingResponse;
import com.booking.dto.booking.ConfirmBookingRequest;
import com.booking.dto.booking.HoldRequest;
import com.booking.dto.booking.HoldResponse;
import com.booking.security.AuthenticatedUser;
import com.booking.service.BookingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;

    @PostMapping("/hold")
    public ResponseEntity<HoldResponse> holdSeats(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody HoldRequest req) {
        return ResponseEntity.ok(bookingService.holdSeats(user.getId(), req));
    }

    @PostMapping("/confirm")
    public ResponseEntity<BookingResponse> confirm(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody ConfirmBookingRequest req) {
        return ResponseEntity.ok(bookingService.confirmBooking(user.getId(), req));
    }

    @DeleteMapping("/hold/{holdToken}")
    public ResponseEntity<Void> releaseHold(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String holdToken) {
        bookingService.releaseHold(user.getId(), holdToken);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public ResponseEntity<Page<BookingResponse>> myBookings(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(bookingService.getUserBookings(user.getId(), pageable));
    }

    @GetMapping("/{reference}")
    public ResponseEntity<BookingResponse> getBooking(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String reference) {
        return ResponseEntity.ok(bookingService.getBookingByReference(user.getId(), reference));
    }
}

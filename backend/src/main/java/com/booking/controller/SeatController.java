package com.booking.controller;

import com.booking.dto.seat.SeatMapResponse;
import com.booking.service.SeatService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/seats")
@RequiredArgsConstructor
public class SeatController {

    private final SeatService seatService;

    @GetMapping("/events/{eventId}")
    public ResponseEntity<SeatMapResponse> getSeatMap(@PathVariable Long eventId) {
        return ResponseEntity.ok(seatService.getSeatMap(eventId));
    }
}

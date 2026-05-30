package com.booking.dto.seat;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SeatMapResponse {
    private Long eventId;
    private String eventTitle;
    private int totalSeats;
    private int availableSeats;
    private int heldSeats;
    private int bookedSeats;
    private List<SeatResponse> seats;
    private Instant generatedAt;
}

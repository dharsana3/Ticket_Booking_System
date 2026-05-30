package com.booking.dto.booking;

import com.booking.dto.seat.SeatResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HoldResponse {
    private String holdToken;
    private Long eventId;
    private List<SeatResponse> seats;
    private BigDecimal totalAmount;
    private Instant expiresAt;
    private long secondsRemaining;
}
